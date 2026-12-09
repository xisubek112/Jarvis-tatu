import os
import re
import sqlite3
from pathlib import Path
from typing import Optional

from fastapi import FastAPI, Header, HTTPException, UploadFile, File
from pydantic import BaseModel, Field
from google import genai

APP_NAME = "MARK LVIII TUIT Agent"
DB_PATH = os.getenv("TUIT_DB_PATH", "/tmp/tuit_agent.db")
API_TOKEN = os.getenv("AGENT_API_TOKEN", "")
GEMINI_API_KEY = os.getenv("GEMINI_API_KEY", "")
GEMINI_MODEL = os.getenv("GEMINI_MODEL", "gemini-2.5-flash")

app = FastAPI(title=APP_NAME, version="0.1.0")


def db():
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    return conn


def init_db():
    Path(DB_PATH).parent.mkdir(parents=True, exist_ok=True)
    with db() as conn:
        conn.execute("""
            CREATE TABLE IF NOT EXISTS knowledge (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                filename TEXT NOT NULL,
                content TEXT NOT NULL,
                created_at DATETIME DEFAULT CURRENT_TIMESTAMP
            )
        """)
        conn.commit()


@app.on_event("startup")
def startup():
    init_db()


def require_token(authorization: Optional[str]):
    if not API_TOKEN:
        raise HTTPException(status_code=503, detail="Backend admin has not configured AGENT_API_TOKEN.")
    if authorization != f"Bearer {API_TOKEN}":
        raise HTTPException(status_code=401, detail="Invalid agent token.")


class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=8000)
    history: list[dict] = Field(default_factory=list)


@app.get("/")
def root():
    return {"name": APP_NAME, "status": "online", "version": "0.1.0"}


@app.get("/health")
def health():
    return {"ok": True, "service": "tuit-agent-backend"}


@app.get("/api/v1/status")
def status(authorization: Optional[str] = Header(default=None)):
    require_token(authorization)
    return {
        "agent": "ready" if GEMINI_API_KEY else "needs_gemini_key",
        "knowledge_documents": count_docs(),
        "lms": "not_configured",
        "lms_note": "Read-only LMS connector awaits verified page structure and user-approved authentication flow.",
        "scheduler": "not_enabled",
    }


def count_docs():
    with db() as conn:
        row = conn.execute("SELECT COUNT(*) AS n FROM knowledge").fetchone()
        return int(row["n"])


def find_knowledge(query: str, limit: int = 5) -> list[str]:
    terms = [x.lower() for x in re.findall(r"[\w'-]{3,}", query)][:12]
    if not terms:
        return []
    with db() as conn:
        rows = conn.execute("SELECT filename, content FROM knowledge ORDER BY id DESC LIMIT 300").fetchall()
    ranked = []
    for row in rows:
        text = row["content"]
        low = text.lower()
        score = sum(low.count(term) for term in terms)
        if score:
            ranked.append((score, row["filename"], text[:5000]))
    ranked.sort(key=lambda x: x[0], reverse=True)
    return [f"FILE: {name}\n{text}" for _, name, text in ranked[:limit]]


@app.post("/api/v1/agent/chat")
def chat(payload: ChatRequest, authorization: Optional[str] = Header(default=None)):
    require_token(authorization)
    if not GEMINI_API_KEY:
        raise HTTPException(status_code=503, detail="GEMINI_API_KEY is not configured on backend.")
    docs = find_knowledge(payload.message)
    context = "\n\n---\n\n".join(docs) if docs else "No matching Obsidian notes were found."
    prompt = (
        "You are MARK LVIII, the user's TUIT study and productivity agent. "
        "Answer in Uzbek unless the user writes in another language. "
        "Use the supplied Obsidian notes as the source of truth; clearly say when notes do not contain an answer. "
        "Never claim you accessed TUIT LMS unless an enabled connector actually supplied the data. "
        "Do not submit assignments, change grades, bypass CAPTCHA, or automate account actions. "
        "For LMS information, request the user to open the relevant page or provide exported information until the read-only connector is verified.\n\n"
        f"OBSIDIAN KNOWLEDGE:\n{context}\n\nUSER REQUEST:\n{payload.message}"
    )
    try:
        client = genai.Client(api_key=GEMINI_API_KEY)
        response = client.models.generate_content(model=GEMINI_MODEL, contents=prompt)
        return {"reply": response.text or "Javob bo‘sh qaytdi.", "knowledge_matches": len(docs)}
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"Gemini request failed: {str(exc)[:300]}")


@app.post("/api/v1/knowledge/upload")
async def upload_knowledge(
    files: list[UploadFile] = File(...),
    authorization: Optional[str] = Header(default=None),
):
    require_token(authorization)
    accepted = 0
    skipped = []
    with db() as conn:
        for item in files:
            name = (item.filename or "note.md").replace("\\", "/").split("/")[-1]
            if not name.lower().endswith(".md"):
                skipped.append(name)
                continue
            raw = await item.read()
            if len(raw) > 1_000_000:
                skipped.append(name + " (over 1 MB)")
                continue
            text = raw.decode("utf-8", errors="replace")
            conn.execute("INSERT INTO knowledge(filename, content) VALUES (?, ?)", (name, text))
            accepted += 1
        conn.commit()
    return {"uploaded": accepted, "skipped": skipped, "total_documents": count_docs()}


@app.get("/api/v1/lms/status")
def lms_status(authorization: Optional[str] = Header(default=None)):
    require_token(authorization)
    return {
        "connected": False,
        "mode": "read_only",
        "message": "LMS page structure and approved login/session method have not yet been verified. No credentials were collected."
    }
