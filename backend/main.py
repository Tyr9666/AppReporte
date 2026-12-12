from fastapi import FastAPI, File, Form, UploadFile, HTTPException
from fastapi.concurrency import run_in_threadpool
from clasificador import clasificar

app = FastAPI(title="Celaya Innova - Clasificador IA")

MAX_BYTES = 5 * 1024 * 1024
PERMITIDOS = {"image/jpeg", "image/png", "image/webp"}

@app.get("/salud")
def salud():
    return {"ok": True}

@app.post("/clasificar")
async def clasificar_endpoint(texto: str | None = Form(None),
                                foto: UploadFile | None = File(None)):
    data, mime = None, "image/jpeg"
    if foto is not None:
        contenido = await foto.read()
        if contenido:
            if foto.content_type not in PERMITIDOS:
                raise HTTPException(415, "Formato de imagen no permitido (usa jpeg, png o webp)")
            if len(contenido) > MAX_BYTES:
                raise HTTPException(413, "La imagen pesa más de 5 MB")
            data, mime = contenido, foto.content_type
    texto = texto.strip() if texto else None
    if not texto and not data:
        raise HTTPException(400, "Envía texto, foto o ambos")
    return await run_in_threadpool(clasificar, texto, data, mime)