from fastapi import FastAPI

app = FastAPI(title="Finance Document Service", version="v1")


@app.get("/health")
def health() -> dict[str, str]:
    return {
        "status": "ok",
        "service": "document-service",
        "version": "v1",
    }
