"""Creates a role-specific starter bank for all 20 roles x 3 levels x 10 sessions x 10 questions.
Existing questions are never overwritten. The generated bank is a baseline that can be extended
with manually curated questions later.
"""
from database import SessionLocal, Role, InterviewSession, Question, initialize_database

ROLE_TOPICS = {
"Python Developer": ["variables and data types","control flow","functions","lists and tuples","dictionaries and sets","OOP in Python","exceptions","modules and packages","iterators and generators","decorators and context managers"],
"Java Developer": ["Java syntax and types","control flow","methods and overloading","arrays and strings","classes and objects","inheritance and polymorphism","interfaces and abstract classes","collections framework","exceptions","JVM and memory management"],
"Frontend Developer": ["HTML semantics","CSS layout","responsive design","JavaScript fundamentals","DOM manipulation","browser events","accessibility","web performance","forms and validation","frontend testing"],
"Backend Developer": ["HTTP fundamentals","REST API design","authentication and authorization","server-side validation","database integration","caching","error handling","background jobs","API security","backend scalability"],
"Full Stack Developer": ["HTML and CSS","JavaScript fundamentals","React components","state management","Node.js fundamentals","REST APIs","database design","authentication","deployment","end-to-end debugging"],
"AI Engineer": ["AI fundamentals","prompt engineering","LLM concepts","embeddings","vector search","RAG pipelines","model evaluation","AI safety","API integration","AI application deployment"],
"Machine Learning Engineer": ["ML workflow","data preprocessing","feature engineering","supervised learning","unsupervised learning","model evaluation","overfitting and regularization","model serving","MLOps","monitoring data drift"],
"Data Analyst": ["data types and quality","Excel analysis","SQL querying","joins and aggregations","data cleaning","descriptive statistics","data visualization","dashboard design","business metrics","communicating insights"],
"Data Scientist": ["statistics","probability","data preparation","exploratory analysis","feature engineering","regression","classification","clustering","model evaluation","experiment design"],
"Data Engineer": ["data pipeline concepts","ETL and ELT","SQL transformations","data modeling","batch processing","stream processing","data quality","orchestration","warehouse design","pipeline monitoring"],
"SQL Developer": ["relational concepts","SELECT queries","filtering and sorting","joins","aggregations","subqueries","CTEs","window functions","indexes","transactions and optimization"],
"Cloud Engineer": ["cloud fundamentals","compute services","storage services","networking","identity and access","scaling","availability","monitoring","backup and recovery","cloud cost optimization"],
"DevOps Engineer": ["Linux fundamentals","Git workflows","CI and CD","build automation","containers","Docker images","Kubernetes basics","infrastructure as code","monitoring and logging","release strategies"],
"Cybersecurity Analyst": ["security principles","network basics","threat modeling","vulnerability management","authentication","access control","encryption","security monitoring","incident response","secure development"],
"Software Engineer": ["programming fundamentals","data structures","algorithms","OOP principles","design patterns","debugging","testing","API design","system design basics","code quality"],
"Android Developer": ["Kotlin fundamentals","Android components","activity lifecycle","layouts and UI","navigation","state management","network requests","local persistence","permissions","Android testing"],
"Flutter Developer": ["Dart fundamentals","Flutter widgets","widget lifecycle","layouts","state management","navigation","async programming","API integration","local storage","Flutter testing"],
"React Developer": ["JSX and components","props and state","hooks","component lifecycle","forms","routing","context and state tools","API calls","performance optimization","React testing"],
"UI/UX Designer": ["design principles","user research","personas and journeys","information architecture","wireframing","prototyping","visual hierarchy","accessibility","usability testing","design systems"],
"QA Engineer": ["testing fundamentals","test case design","test planning","manual testing","bug reporting","regression testing","API testing","automation concepts","performance testing","test metrics"]
}

LEVEL_STYLE = {
"Easy": ("explain the concept in simple terms and give a small practical example", "A good beginner answer defines the idea, explains its purpose, and gives a clear example."),
"Medium": ("explain how you would apply the concept in a real project, including one trade-off", "A strong intermediate answer connects the concept to implementation, explains the reasoning, and mentions a relevant trade-off."),
"Hard": ("analyse a realistic engineering scenario involving the concept, outline your solution, and discuss edge cases", "A strong advanced answer states assumptions, compares options, handles edge cases, and explains how the solution would be measured.")
}
PATTERNS = [
"How would you {task} for {topic}?",
"What are the most important principles of {topic}, and why do they matter?",
"Describe a practical example where you used {topic}. What steps would you follow?",
"What common mistakes occur with {topic}, and how would you prevent them?",
"How would you troubleshoot a problem related to {topic} in a production project?",
"Compare two approaches used for {topic}. When would you choose each?",
"What questions would you ask before implementing {topic} in a new project?",
"How can you test whether an implementation of {topic} is correct and reliable?",
"Explain the impact of {topic} on performance, maintainability, or security.",
"Design a small solution that demonstrates {topic}. Explain your decisions."
]
TASKS = ["implement and validate", "explain and demonstrate", "debug and improve", "design a maintainable solution for"]

def build_question(role, level, session_no, q_no):
    topic = ROLE_TOPICS[role][(session_no - 1 + q_no - 1) % len(ROLE_TOPICS[role])]
    action, rubric = LEVEL_STYLE[level]
    pattern = PATTERNS[(q_no - 1) % len(PATTERNS)]
    task = TASKS[(session_no + q_no - 2) % len(TASKS)]
    question = pattern.format(topic=topic, task=task)
    if level == "Easy":
        question += " " + "Please keep your explanation beginner-friendly."
    elif level == "Medium":
        question += " Include a realistic project example."
    else:
        question += " State assumptions, alternatives, risks, and validation steps."
    sample = (
        f"For {topic} in a {role} role, I would first clarify the requirement and expected outcome. "
        f"Then I would choose an approach suitable for the project, implement it in small steps, "
        f"and validate it with representative examples and edge cases. I would keep the solution "
        f"readable, secure, and maintainable. {action.capitalize()}. "
        f"I would also monitor the result and improve it based on feedback."
    )
    explanation = f"{rubric} For this role, connect your answer specifically to {topic}. Mention the tools or techniques you would use and one practical example."
    return question, sample, explanation

def seed_questions():
    initialize_database()
    db = SessionLocal()
    added = skipped = 0
    try:
        for role_name, topics in ROLE_TOPICS.items():
            role = db.query(Role).filter_by(name=role_name).first()
            for level in ("Easy", "Medium", "Hard"):
                for session_no in range(1, 11):
                    session = db.query(InterviewSession).filter_by(
                        role_id=role.id, difficulty=level, session_number=session_no
                    ).first()
                    for q_no in range(1, 11):
                        exists = db.query(Question).filter_by(
                            session_id=session.id, question_number=q_no
                        ).first()
                        if exists:
                            skipped += 1
                            continue
                        q, answer, explanation = build_question(role_name, level, session_no, q_no)
                        db.add(Question(session_id=session.id, question_number=q_no,
                                        question_text=q, sample_answer=answer, explanation=explanation))
                        added += 1
        db.commit()
        print(f"Question bank seeding completed. Added: {added}; preserved existing: {skipped}")
    except Exception:
        db.rollback()
        raise
    finally:
        db.close()

if __name__ == "__main__":
    seed_questions()
