from fastapi import FastAPI, HTTPException, Query
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field
from sqlalchemy import func
from pathlib import Path
import re
from database import BASE_DIR, SessionLocal, Role, InterviewSession, Question, AnswerRecord, initialize_database

STATIC_DIR = BASE_DIR / "static"
app = FastAPI(title="AI Interview Coach", version="2.0.0",
              description="Free mock interview practice and answer feedback.")
if STATIC_DIR.exists():
    app.mount("/static", StaticFiles(directory=str(STATIC_DIR)), name="static")

class AnalyseRequest(BaseModel):
    question: str
    answer: str = Field(min_length=1, max_length=10000)
    role: str = "Software Engineer"
    difficulty: str = "Easy"
    session_number: int = 1
    save_consent: bool = False
    sample_answer: str = ""

def tokens(text):
    return set(re.findall(r"[a-zA-Z0-9+#.]+", (text or "").lower()))

def analyse_answer(question, answer, sample_answer=""):
    words = re.findall(r"\b[\w+#.-]+\b", answer or "")
    answer_tokens = tokens(answer)
    reference_tokens = tokens(sample_answer)
    stop = {"this","that","with","from","what","when","where","which","would","could","should","have","will","your","about","then","they","them","there","their","into","also","than","the","and","for","are","was","were","you"}
    keywords = {w for w in reference_tokens if len(w) > 2 and w not in stop}
    if keywords:
        matched = keywords & answer_tokens
        keyword_score = round(100 * len(matched) / len(keywords))
    else:
        matched = set()
        keyword_score = min(100, len(words) * 3)
    completeness = min(100, round(len(words) / 45 * 100))
    relevance = min(100, round((keyword_score * 0.75) + (min(100, len(words) * 2) * 0.25)))
    overall = round(relevance * 0.45 + keyword_score * 0.35 + completeness * 0.20)
    feedback = []
    if len(words) < 15:
        feedback.append("Answer konjam short-ah irukku. Definition + example + use case add pannu.")
    else:
        feedback.append("Good start. Answer-la practical example and clear structure maintain pannu.")
    if keyword_score < 50:
        feedback.append("Reference answer-la irukkura important technical concepts innum include pannanum.")
    else:
        feedback.append("Relevant concepts cover pannirukka. Innum specific technical detail add pannalaam.")
    if completeness < 60:
        feedback.append("Answer completeness improve panna steps, example, edge cases explain pannu.")
    if not answer.strip():
        feedback.append("Answer provide pannunga.")
    return {
        "overall_score": overall, "relevance_score": relevance,
        "keyword_score": keyword_score, "completeness_score": completeness,
        "matched_keywords": sorted(matched)[:30],
        "missing_keywords": sorted(keywords - answer_tokens)[:30],
        "feedback": feedback,
        "disclaimer": "Indha score rule-based practice feedback mattum; human interviewer evaluation illa."
    }

@app.on_event("startup")
def startup():
    initialize_database()

@app.get("/")
def home():
    index = STATIC_DIR / "index.html"
    if not index.exists():
        raise HTTPException(500, "static/index.html file missing")
    return FileResponse(index)

@app.get("/api/health")
def health():
    return {"status": "ok", "app": "AI Interview Coach"}

@app.get("/api/roles")
def get_roles():
    db = SessionLocal()
    try:
        return {"roles": [{"id": r.id, "name": r.name} for r in db.query(Role).order_by(Role.name).all()]}
    finally:
        db.close()

@app.get("/api/levels")
def levels():
    return {"levels": ["Easy", "Medium", "Hard"]}

@app.get("/api/sessions")
def sessions(role_id: int, difficulty: str = Query(...)):
    if difficulty not in ("Easy", "Medium", "Hard"):
        raise HTTPException(400, "Invalid difficulty")
    db = SessionLocal()
    try:
        rows = db.query(InterviewSession).filter_by(role_id=role_id, difficulty=difficulty).order_by(InterviewSession.session_number).all()
        return {"sessions": [{"id": x.id, "session_number": x.session_number} for x in rows]}
    finally:
        db.close()

@app.get("/api/questions")
def questions(role_id: int, difficulty: str, session_number: int):
    db = SessionLocal()
    try:
        session = db.query(InterviewSession).filter_by(role_id=role_id, difficulty=difficulty, session_number=session_number).first()
        if not session:
            raise HTTPException(404, "Session not found")
        rows = db.query(Question).filter_by(session_id=session.id).order_by(Question.question_number).all()
        return {"role_id": role_id, "difficulty": difficulty, "session_number": session_number,
                "total_questions": len(rows),
                "questions": [{"id": q.id, "question_number": q.question_number,
                               "question": q.question_text, "sample_answer": q.sample_answer,
                               "explanation": q.explanation} for q in rows]}
    finally:
        db.close()

@app.get("/api/catalog/summary")
def catalog_summary():
    db = SessionLocal()
    try:
        role_count = db.query(func.count(Role.id)).scalar()
        session_count = db.query(func.count(InterviewSession.id)).scalar()
        question_count = db.query(func.count(Question.id)).scalar()
        return {"roles": role_count, "levels": 3, "sessions": session_count,
                "questions": question_count, "target_question_slots": 6000}
    finally:
        db.close()

@app.post("/api/analyse")
def analyse(req: AnalyseRequest):
    result = analyse_answer(req.question, req.answer, req.sample_answer)
    if req.save_consent:
        db = SessionLocal()
        try:
            db.add(AnswerRecord(
                role_name=req.role, difficulty=req.difficulty,
                session_number=req.session_number, question_text=req.question,
                answer_text=req.answer, overall_score=result["overall_score"],
                relevance_score=result["relevance_score"],
                keyword_score=result["keyword_score"],
                completeness_score=result["completeness_score"],
                feedback=" | ".join(result["feedback"]), consent_to_save=True
            ))
            db.commit()
        finally:
            db.close()
    return result

@app.get("/api/history")
def history(limit: int = 30):
    db = SessionLocal()
    try:
        rows = db.query(AnswerRecord).order_by(AnswerRecord.created_at.desc()).limit(min(max(limit, 1), 100)).all()
        return {"history": [{
            "id": x.id, "role": x.role_name, "difficulty": x.difficulty,
            "session_number": x.session_number, "question": x.question_text,
            "overall_score": x.overall_score, "created_at": x.created_at.isoformat() if x.created_at else None
        } for x in rows]}
    finally:
        db.close()

@app.get("/api/dashboard")
def dashboard():
    db = SessionLocal()
    try:
        rows = db.query(AnswerRecord).all()
        avg = round(sum(x.overall_score or 0 for x in rows) / len(rows), 1) if rows else 0
        return {"answers_saved": len(rows), "average_score": avg,
                "best_score": max([x.overall_score or 0 for x in rows], default=0)}
    finally:
        db.close()
