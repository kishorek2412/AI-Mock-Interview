AI INTERVIEW COACH - SETUP (Tanglish)

1. ZIP extract pannu.
2. Folder open panni, existing project irundha interview_coach.db file-ku backup eduthu vai.
3. Python 3.10+ install irukkanum.
4. Terminal / CMD-la project folder open pannu.
5. Commands run pannu:

   python -m venv venv
   venv\Scripts\activate
   pip install -r requirements.txt
   python seed_questions.py
   uvicorn app:app --reload

6. Browser-la open pannu:
   http://127.0.0.1:8000

IMPORTANT:
- Existing database file irundha, adha delete panna vendam. New code old tables-ai preserve pannum; missing roles/sessions/questions mattum add pannum.
- Existing database-ai use panna munnaadi copy panni backup vai.
- `static/interviewer.jpg` nu un kitta interviewer photo irundha andha file-ai copy pannu. Illena app AI initials fallback kaattum.
- Chrome browser use pannina Tamil/English speech recognition work aagura chance adhigam. Browser speech recognition service internet/browser support depend aagum.
- Speech recognition audio browser service-kku process aagalam; indha app server-la raw audio save pannaadhu.
- Answer text local SQLite database-la save aagum only if consent checkbox tick pannina.
- Camera preview optional. Current build camera availability/preview mattum; facial emotion or eye-contact accuracy claim pannaadhu.
- Score is rule-based practice estimate; actual semantic AI judgement / hiring decision illa.
- 6000 slots role/level/session-wise seed aagum. Newly generated baseline questions are structured templates and should be reviewed/expanded before claiming they are all individually expert-curated.
- Public internet-la deploy panna munnaadi login/authentication, HTTPS, rate limiting, backups, privacy policy and database protection add pannanum.
