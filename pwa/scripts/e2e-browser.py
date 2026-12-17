"""Pruebas de navegador sobre una instancia local de examen con datos ficticios."""
import base64
import os
import re
import uuid
from urllib.parse import urlparse

from playwright.sync_api import expect, sync_playwright


QA_IMAGE = base64.b64decode(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/a1sAAAAASUVORK5CYII="
)


def image_file(name):
    return {"name": name, "mimeType": "image/png", "buffer": QA_IMAGE}


def main():
    url = os.environ["CLORO_E2E_URL"].rstrip("/")
    password = os.environ["CLORO_E2E_PASSWORD"]
    if urlparse(url).hostname not in ("localhost", "127.0.0.1"):
        raise ValueError("Las pruebas de escritura solo admiten una instancia local.")
    if os.environ.get("CLORO_E2E_ALLOW_WRITES") != "synthetic-local":
        raise ValueError("Usa una base aislada de examen y habilita escrituras sintéticas.")

    with sync_playwright() as playwright:
        local_certificate = os.environ.get("CLORO_E2E_INSECURE_LOCAL_CERT") == "1"
        options = {"headless": True, "args": ["--no-sandbox"]}
        if local_certificate:
            options["args"].append("--ignore-certificate-errors")
        if os.environ.get("CLORO_E2E_BROWSER"):
            options["executable_path"] = os.environ["CLORO_E2E_BROWSER"]
        browser = playwright.chromium.launch(**options)
        try:
            for role in ("operario", "supervisor", "auditor", "jefatura"):
                context = browser.new_context(viewport={"width": 390, "height": 844},
                                              ignore_https_errors=local_certificate,
                                              permissions=["geolocation"],
                                              geolocation={"latitude": -33.7, "longitude": -71.2})
                # Mantiene el estado de red simulado también durante la recarga.
                context.add_init_script("""(() => {
                  const nativeOnline = Object.getOwnPropertyDescriptor(Navigator.prototype, 'onLine').get;
                  Object.defineProperty(navigator, 'onLine', {get() {
                    return localStorage.getItem('cloro-qa-offline') === 'true' ? false : nativeOnline.call(navigator);
                  }});
                })()""")
                page = context.new_page()
                page.set_default_timeout(20000)
                errors = []
                page.on("pageerror", lambda error: errors.append(str(error)))
                page.goto(url)
                if role == "operario":
                    page.locator('input[name="correo"]').fill(role + "@example.com")
                    page.locator('input[name="clave"]').fill(password + "-incorrecta")
                    page.get_by_role("button", name="Continuar", exact=True).click()
                    expect(page.get_by_role("alert")).to_be_visible()
                page.locator('input[name="correo"]').fill(role + "@example.com")
                page.locator('input[name="clave"]').fill(password)
                page.get_by_role("button", name="Continuar", exact=True).click()
                expect(page.locator(".shell")).to_be_visible()
                expect(page.get_by_role("heading", name=re.compile("Hola,"))).to_be_visible()
                nav = page.get_by_role("navigation", name="Navegación principal")
                for tab, selector in (("Mapa", "#mapa"), ("Historial", "#historial"),
                                      ("Alertas", "#alertas"), ("Perfil", "#perfil"),
                                      ("Mediciones", "#mediciones")):
                    nav.get_by_role("button", name=tab, exact=True).click()
                    expect(page.locator(selector)).to_be_visible()
                save = page.get_by_role("button", name="Guardar y enviar medición")
                if role == "auditor":
                    expect(save).to_have_count(0)
                    expect(page.get_by_text("El rol Auditor tiene acceso de solo lectura.")).to_be_visible()
                else:
                    expect(save).to_be_visible()
                if role == "operario":
                    page.evaluate("""() => Promise.race([
                      navigator.serviceWorker.ready.then(() => true),
                      new Promise((_, reject) => setTimeout(() => reject(Error('Service Worker no disponible')), 30000))
                    ])""")
                    page.reload(wait_until="domcontentloaded")
                    page.wait_for_function("navigator.serviceWorker.controller !== null", timeout=30000)
                    expect(page.locator(".shell")).to_be_visible()
                    nav.get_by_role("button", name="Mediciones", exact=True).click()
                    point_id = page.locator('select[name="puntoId"]').input_value()
                    count_readings = """async id => {
                      const session = JSON.parse(sessionStorage.getItem('session'));
                      const response = await fetch('/api/v1/mediciones?puntoId=' + id, {
                        headers: {Authorization: 'Bearer ' + session.token}
                      });
                      if (!response.ok) throw Error('Historial no disponible');
                      return (await response.json()).length;
                    }"""
                    before = page.evaluate(count_readings, point_id)
                    page.get_by_text("Datos complementarios", exact=True).click()
                    page.get_by_role("button", name="Obtener ubicación GPS", exact=False).click()
                    expect(page.get_by_text("Ubicación obtenida", exact=False)).to_be_visible()
                    page.locator('input[name="temperaturaAguaC"]').fill("18.5")
                    page.locator('input[name="nivel"]').fill("21")
                    save.click()
                    expect(page.get_by_role("alert").filter(has_text="Cloro")).to_be_visible()
                    page.locator('input[name="nivel"]').fill("0.5")
                    # Bloquea también las solicitudes iniciadas durante la recarga.
                    # La emulación offline del navegador puede aplicarse tarde.
                    def bloquear_api(route):
                        route.abort("internetdisconnected")
                    context.route("**/api/**", bloquear_api)
                    page.evaluate("localStorage.setItem('cloro-qa-offline', 'true')")
                    context.set_offline(True)
                    expect(page.locator(".sync-indicator")).to_contain_text("Sin internet")
                    save.click()
                    expect(page.locator(".sync-indicator")).to_contain_text("Mediciones pendientes 1")
                    queued = page.evaluate("""() => new Promise((resolve, reject) => {
                      const request = indexedDB.open('medicion-cloro-offline', 3);
                      request.onsuccess = () => {
                        const db = request.result;
                        const read = db.transaction('pending-measurements').objectStore('pending-measurements').getAll();
                        read.onsuccess = () => { resolve(read.result.length); db.close(); };
                        read.onerror = () => reject(read.error);
                      };
                      request.onerror = () => reject(request.error);
                    })""")
                    assert queued == 1, queued
                    page.reload(wait_until="domcontentloaded")
                    expect(page.locator(".shell")).to_be_visible()
                    expect(page.locator(".sync-indicator")).to_contain_text("Mediciones pendientes 1")
                    context.unroute("**/api/**", bloquear_api)
                    context.set_offline(False)
                    page.evaluate("localStorage.removeItem('cloro-qa-offline')")
                    page.evaluate("window.dispatchEvent(new Event('online'))")
                    expect(page.locator(".sync-indicator")).to_contain_text("Mediciones pendientes 0", timeout=40000)
                    assert page.evaluate(count_readings, point_id) == before + 1
                    persisted = page.evaluate("""async id => {
                      const session = JSON.parse(sessionStorage.getItem('session'));
                      const response = await fetch('/api/v1/mediciones?puntoId=' + id, {
                        headers: {Authorization: 'Bearer ' + session.token}
                      });
                      return (await response.json()).find(item => Number(item.nivelCloroMgL) === 0.5);
                    }""", point_id)
                    assert persisted and float(persisted["latitud"]) == -33.7
                    assert float(persisted["longitud"]) == -71.2
                    assert float(persisted["temperaturaAguaC"]) == 18.5
                    nav.get_by_role("button", name="Mediciones", exact=True).click()
                    page.locator('input[name="nivel"]').fill("3.0")
                    save.click()
                    expect(page.get_by_text("1 medición recibida por el servidor.")).to_be_visible(timeout=40000)
                    nav.get_by_role("button", name="Historial", exact=True).click()
                    with page.expect_download() as download:
                        page.get_by_role("button", name="Exportar CSV").click()
                    assert download.value.suggested_filename.endswith(".csv")
                    normal = page.locator(".history-row").filter(has_text="3.000 mg/L").first
                    normal.get_by_role("button", name="Editar").click()
                    page.locator('input[name="nivel"]').fill("3.5")
                    page.get_by_role("button", name="Guardar cambios").click()
                    expect(page.get_by_text("Cambio recibido por el servidor.")).to_be_visible()
                    nav.get_by_role("button", name="Historial", exact=True).click()
                    corrected = page.locator(".history-row").filter(has_text="3.500 mg/L").first
                    corrected.get_by_text("Ver cambios", exact=True).click()
                    expect(corrected.get_by_text("Cloro anterior 3.000 mg/L", exact=False)).to_be_visible()
                    nav.get_by_role("button", name="Perfil", exact=True).click()
                    page.locator('#foto input[type="file"]').first.set_input_files(image_file("qa.png"))
                    expect(page.get_by_text("Fotografía guardada en este dispositivo.")).to_be_visible()
                    page.get_by_label("Reemplazar fotografía").set_input_files(image_file("qa-reemplazo.png"))
                    expect(page.get_by_text("Fotografía reemplazada en este dispositivo.")).to_be_visible()
                    page.once("dialog", lambda dialog: dialog.accept())
                    page.get_by_role("button", name="Eliminar fotografía seleccionada").click()
                    expect(page.get_by_text("Fotografía local eliminada. Las mediciones se conservaron.")).to_be_visible()
                    nav.get_by_role("button", name="Perfil", exact=True).click()
                    page.locator('input[name="telefono"]').fill("+56912345678")
                    page.get_by_role("button", name="Guardar teléfono").click()
                    expect(page.get_by_text("Teléfono actualizado en tu cuenta.")).to_be_visible()
                    page.get_by_label("Actualizar foto de perfil").set_input_files(image_file("perfil-qa.png"))
                    expect(page.get_by_text("Fotografía de perfil guardada para tu cuenta.")).to_be_visible()
                    page.once("dialog", lambda dialog: dialog.accept())
                    page.get_by_role("button", name="Eliminar foto de perfil").click()
                    expect(page.get_by_text("Fotografía de perfil eliminada.")).to_be_visible()
                if role == "supervisor":
                    nav.get_by_role("button", name="Alertas", exact=True).click()
                    alert = page.locator(".alert-row.active").first
                    expect(alert).to_be_visible()
                    page.once("dialog", lambda dialog: dialog.accept("Acción correctiva de prueba QA"))
                    alert.get_by_role("button", name="Registrar acción correctiva").click()
                    expect(page.get_by_text("Acción correctiva registrada.")).to_be_visible()
                    alert.get_by_role("button", name="Cerrar alerta", exact=False).click()
                    expect(page.get_by_text("Alerta cerrada.")).to_be_visible()
                if role == "auditor":
                    denied = page.evaluate("""async () => {
                      const session = JSON.parse(sessionStorage.getItem('session'));
                      const points = await fetch('/api/v1/puntos', {headers: {Authorization: 'Bearer ' + session.token}});
                      const id = (await points.json())[0].id;
                      const response = await fetch('/api/v1/mediciones', {method: 'POST', headers: {
                        Authorization: 'Bearer ' + session.token, 'Content-Type': 'application/json'
                      }, body: JSON.stringify({puntoId: id, nivelCloroMgL: 3.5})});
                      return response.status;
                    }""")
                    assert denied == 403, denied
                if role == "jefatura":
                    nav.get_by_role("button", name="Inicio", exact=True).click()
                    page.get_by_text("Administrar empresas, granjas y trabajadores", exact=True).click()
                    expect(page.get_by_role("heading", name="Crear trabajador en una empresa")).to_be_visible()
                    suffix = uuid.uuid4().hex[:10]
                    farm_name = "Granja QA " + suffix
                    farm_form = page.locator("#company-admin form").filter(
                        has=page.get_by_role("button", name="Registrar granja", exact=True))
                    farm_form.locator('input[name="nombre"]').fill(farm_name)
                    farm_form.get_by_role("button", name="Registrar granja", exact=True).click()
                    expect(page.get_by_text("Granja creada sin reiniciar el servidor.")).to_be_visible()
                    worker = page.locator("#company-admin form").filter(
                        has=page.get_by_role("button", name="Crear cuenta", exact=True))
                    worker.locator('input[name="nombre"]').fill("Trabajador QA " + suffix)
                    worker.locator('input[name="correo"]').fill("qa-" + suffix + "@example.com")
                    worker.locator('input[name="direccion"]').fill("Dirección QA")
                    worker.locator('input[name="clave"]').fill(password)
                    worker.locator('select[name="granjasIds"]').select_option(label=farm_name)
                    worker.get_by_role("button", name="Crear cuenta", exact=True).click()
                    expect(page.get_by_text("Cuenta de trabajador creada y limitada a las granjas seleccionadas.")).to_be_visible()
                assert not errors, errors
                page.get_by_role("button", name="Salir", exact=True).click()
                expect(page.get_by_role("button", name="Continuar", exact=True)).to_be_visible()
                context.close()
                print(f"Rol {role}: acceso, navegación y permisos de interfaz correctos.", flush=True)
        finally:
            browser.close()


if __name__ == "__main__":
    main()
