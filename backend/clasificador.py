import os, json, pathlib
from dotenv import load_dotenv
from google import genai
from google.genai import types

BASE = pathlib.Path(__file__).resolve().parent
DATA = BASE / "data"
load_dotenv(BASE / ".env")

MODEL = os.environ["GEMINI_MODEL"]
client = genai.Client(api_key=os.environ["GEMINI_API_KEY"])

VALIDOS = json.loads((DATA / "catalogo_validacion.json").read_text(encoding="utf-8"))
CATALOGO = (DATA / "catalogo_prompt.txt").read_text(encoding="utf-8")
_p = DATA / "pistas.json"
PISTAS = "\n".join(f"- {k}: {v}" for k, v in
                   json.loads(_p.read_text(encoding="utf-8")).items()) if _p.exists() else ""
SYSTEM = ((BASE / "prompt_system.txt").read_text(encoding="utf-8")
          .replace("{{CATALOGO}}", CATALOGO).replace("{{PISTAS}}", PISTAS))

TIPOS = {"alumbrado", "bache", "arbol", "basura", "animal_muerto",
         "recoleccion", "agua", "otro"}

def _revision(motivo):
    return {"tipo": "otro", "claveArea": None, "claveServicio": None,
            "confianza": 0.0, "resumen": "", "esJumapa": False,
            "requiereRevision": True, "destino": "revision", "motivo": motivo}

def _normaliza(d):
    tipo = d.get("tipo") if d.get("tipo") in TIPOS else "otro"
    cs = d.get("claveServicio")
    rev = bool(d.get("requiereRevision"))
    motivo = str(d.get("motivo") or "")
    try:
        cs = int(cs) if cs is not None else None
    except (TypeError, ValueError):
        cs = None
    if cs is not None and str(cs) not in VALIDOS:
        cs, rev, motivo = None, True, "clave fuera del catálogo"
    area = VALIDOS[str(cs)]["claveArea"] if cs is not None else None
    try:
        conf = max(0.0, min(1.0, float(d.get("confianza", 0))))
    except (TypeError, ValueError):
        conf = 0.0
    if conf < 0.6:
        rev = True
    jumapa = tipo == "agua" or bool(d.get("esJumapa"))
    if jumapa:
        destino = "jumapa"
    elif tipo == "otro" or rev:
        destino = "revision"
    elif cs is not None:
        destino = "siac"
    else:
        destino = "pendiente"
    return {"tipo": tipo, "claveArea": area, "claveServicio": cs,
            "confianza": conf, "resumen": str(d.get("resumen") or ""),
            "esJumapa": jumapa, "requiereRevision": rev,
            "destino": destino, "motivo": motivo}

def clasificar(texto=None, foto=None, mime="image/jpeg"):
    if not texto and not foto:
        return _revision("sin texto ni foto")
    partes = []
    if foto:
        partes.append(types.Part.from_bytes(data=foto, mime_type=mime))
    partes.append(texto.strip() if texto else "(sin texto, clasifica solo con la foto)")
    try:
        r = client.models.generate_content(
            model=MODEL, contents=partes,
            config=types.GenerateContentConfig(
                system_instruction=SYSTEM,
                response_mime_type="application/json",
                temperature=0.1))
        d = json.loads(r.text)
        if not isinstance(d, dict):
            return _revision("respuesta no válida")
    except Exception as e:
        return _revision(f"error del modelo: {type(e).__name__}")
    return _normaliza(d)