from pathlib import Path
from sqlalchemy import create_engine, Column, Integer, String, ForeignKey, UniqueConstraint, Text, Float, DateTime, Boolean
from sqlalchemy.orm import declarative_base, sessionmaker
from datetime import datetime

BASE_DIR = Path(__file__).resolve().parent
DATABASE_PATH = BASE_DIR / "interview_coach.db"
DATABASE_URL = f"sqlite:///{DATABASE_PATH.as_posix()}"

engine = create_engine(DATABASE_URL, connect_args={"check_same_thread": False})
SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)
Base = declarative_base()

ROLES = [
    "Python Developer", "Java Developer", "Frontend Developer",
    "Backend Developer", "Full Stack Developer", "AI Engineer",
    "Machine Learning Engineer", "Data Analyst", "Data Scientist",
    "Data Engineer", "SQL Developer", "Cloud Engineer", "DevOps Engineer",
    "Cybersecurity Analyst", "Software Engineer", "Android Developer",
    "Flutter Developer", "React Developer", "UI/UX Designer", "QA Engineer"
]
DIFFICULTIES = ["Easy", "Medium", "Hard"]

class Role(Base):
    __tablename__ = "roles"
    id = Column(Integer, primary_key=True, index=True)
    name = Column(String(100), unique=True, nullable=False)

class InterviewSession(Base):
    __tablename__ = "interview_sessions"
    id = Column(Integer, primary_key=True, index=True)
    role_id = Column(Integer, ForeignKey("roles.id"), nullable=False)
    difficulty = Column(String(20), nullable=False)
    session_number = Column(Integer, nullable=False)
    __table_args__ = (UniqueConstraint("role_id", "difficulty", "session_number", name="unique_role_level_session"),)

class Question(Base):
    __tablename__ = "questions"
    id = Column(Integer, primary_key=True, index=True)
    session_id = Column(Integer, ForeignKey("interview_sessions.id"), nullable=False)
    question_text = Column(String(2000), nullable=False)
    sample_answer = Column(Text, nullable=True)
    explanation = Column(Text, nullable=True)
    question_number = Column(Integer, nullable=False)
    __table_args__ = (UniqueConstraint("session_id", "question_number", name="unique_session_question"),)

class AnswerRecord(Base):
    __tablename__ = "answer_records"
    id = Column(Integer, primary_key=True, index=True)
    role_name = Column(String(100), nullable=False)
    difficulty = Column(String(20), nullable=False)
    session_number = Column(Integer, nullable=False)
    question_text = Column(Text, nullable=False)
    answer_text = Column(Text, nullable=False)
    overall_score = Column(Float, default=0)
    relevance_score = Column(Float, default=0)
    keyword_score = Column(Float, default=0)
    completeness_score = Column(Float, default=0)
    feedback = Column(Text, nullable=True)
    consent_to_save = Column(Boolean, default=False)
    created_at = Column(DateTime, default=datetime.utcnow)

def initialize_database():
    Base.metadata.create_all(bind=engine)
    db = SessionLocal()
    try:
        for role_name in ROLES:
            role = db.query(Role).filter(Role.name == role_name).first()
            if not role:
                role = Role(name=role_name)
                db.add(role)
                db.flush()
            for difficulty in DIFFICULTIES:
                for session_number in range(1, 11):
                    exists = db.query(InterviewSession).filter_by(
                        role_id=role.id, difficulty=difficulty, session_number=session_number
                    ).first()
                    if not exists:
                        db.add(InterviewSession(role_id=role.id, difficulty=difficulty, session_number=session_number))
        db.commit()
        print("Database initialized. Existing records preserved.")
    except Exception:
        db.rollback()
        raise
    finally:
        db.close()
