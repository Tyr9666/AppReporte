import truststore
truststore.inject_into_ssl()

import json, re, time, pathlib, requests
import xml.etree.ElementTree as ET

URL = "https://hackaton2026.celaya.gob.mx/WebService.asmx"
NS = "http://siacApp.gob/"
OUT = pathlib.Path(__file__).resolve().parent.parent / "data"
OUT.mkdir(parents=True, exist_ok=True)

USAR = {105, 106, 109}   # las únicas áreas del entorno de pruebas

# Se quedan en la validación pero NO en el prompt (trámites, obras, duplicados)
EXCLUIR_PROMPT = {
    2, 4, 5, 7, 8, 9, 10, 13, 14, 22, 23, 24, 25, 29, 30, 33, 35,   # alumbrado
    37, 39, 40, 53, 55, 150, 151, 152,                                # parques
}

def consulta(catalogo, clave_area=""):
    body = f'''<?xml version="1.0" encoding="utf-8"?>
<soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/"><soap:Body>
<ConsultaCatalogosSIAC xmlns="{NS}"><nombreCatalogo>{catalogo}</nombreCatalogo>
<calveArea>{clave_area}</calveArea></ConsultaCatalogosSIAC></soap:Body></soap:Envelope>'''
    r = requests.post(URL, data=body.encode("utf-8"), timeout=30, headers={
        "Content-Type": "text/xml; charset=utf-8",
        "SOAPAction": f'"{NS}ConsultaCatalogosSIAC"'})
    r.raise_for_status()
    root = ET.fromstring(r.text)
    res = next(e for e in root.iter() if e.tag.endswith("Result"))
    return filas(json.loads(res.text))

def filas(d):
    if isinstance(d, dict):
        d = next((v for v in d.values() if isinstance(v, list)), [d])
    return d

def limpia(n):
    n = re.sub(r"(?i)^reportede", "Reporte de ", n)
    n = n.replace("Parquesy", "Parques y")
    return re.sub(r"(?<=[a-z])(?=[A-Z])", " ", n).strip()

def cache(nombre, fn):
    f = OUT / nombre
    if f.exists():
        return json.loads(f.read_text(encoding="utf-8"))
    d = fn()
    f.write_text(json.dumps(d, ensure_ascii=False, indent=1), encoding="utf-8")
    return d

areas = cache("areas.json", lambda: consulta("catalogoAreas"))
servicios = {}
for a in areas:
    ca = int(a["claveArea"])
    if ca not in USAR:
        continue
    servicios[ca] = cache(f"servicios_{ca}.json",
        lambda ca=ca: (time.sleep(0.3), consulta("catalogoServiciosxArea", ca))[1])
cache("colonias.json", lambda: consulta("catalogoColonias"))

lineas, validos = [], {}
for a in areas:
    ca = int(a["claveArea"])
    if ca not in USAR:
        continue
    lineas.append(f'ÁREA {ca}: {limpia(a["nombre"])}')
    for s in servicios[ca]:
        cs = int(s["claveServicio"])
        validos[cs] = {"claveArea": ca, "servicio": s["servicio"].strip(),
                       "tiempo": s.get("tiempo")}
        if cs not in EXCLUIR_PROMPT:
            lineas.append(f'  - {cs}: {s["servicio"].strip().title()}')

txt = "\n".join(lineas)
(OUT / "catalogo_prompt.txt").write_text(txt, encoding="utf-8")
(OUT / "catalogo_validacion.json").write_text(
    json.dumps(validos, ensure_ascii=False, indent=1), encoding="utf-8")
print(f"{len(validos)} servicios válidos, ~{len(txt)//4} tokens en el prompt")