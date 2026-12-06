const $ = (id) => document.getElementById(id);
let currentQuestions = [], currentIndex = 0, timerInterval = null, secondsLeft = 120;
let recognition = null, isListening = false, finalTranscript = "", cameraStream = null;

async function api(url, options={}) {
  const response = await fetch(url, {headers: {"Content-Type":"application/json"}, ...options});
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.detail || "Request failed");
  return data;
}
function setStatus(message, target="setupStatus") { $(target).textContent = message; }

async function loadRoles() {
  try {
    const data = await api("/api/roles");
    $("role").innerHTML = data.roles.map(r => `<option value="${r.id}">${escapeHtml(r.name)}</option>`).join("");
    await loadSessions();
  } catch(e) { setStatus("Roles load aagala. Server running-ah check pannu: " + e.message); }
}
function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, c => ({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
}
async function loadSessions() {
  const roleId = $("role").value, difficulty = $("difficulty").value;
  if (!roleId) return;
  try {
    const data = await api(`/api/sessions?role_id=${encodeURIComponent(roleId)}&difficulty=${encodeURIComponent(difficulty)}`);
    $("session").innerHTML = data.sessions.map(s => `<option value="${s.session_number}">Session ${s.session_number}</option>`).join("");
  } catch(e) { setStatus(e.message); }
}
async function startInterview() {
  try {
    setStatus("Questions load aagudhu...");
    const roleId = $("role").value, difficulty = $("difficulty").value, session = $("session").value;
    const data = await api(`/api/questions?role_id=${roleId}&difficulty=${difficulty}&session_number=${session}`);
    if (!data.questions.length) throw new Error("Indha session-la questions illa. seed_questions.py run pannu.");
    currentQuestions = data.questions; currentIndex = 0;
    $("interviewPanel").classList.remove("hidden");
    showQuestion(); setStatus(`${data.questions.length} questions ready.`);
    $("interviewPanel").scrollIntoView({behavior:"smooth", block:"start"});
  } catch(e) { setStatus(e.message); }
}
function showQuestion() {
  const q = currentQuestions[currentIndex];
  if (!q) return;
  $("question").textContent = q.question;
  $("questionCount").textContent = `Question ${currentIndex+1} / ${currentQuestions.length}`;
  $("answerText").value = "";
  resetScores(); startTimer();
  $("analysisStatus").textContent = "";
}
function resetScores() {
  $("overallScore").textContent = "—";
  ["relevance","keyword","completeness"].forEach(k => { $(k+"Score").textContent = "—"; $(k+"Bar").style.width = "0%"; });
  $("feedbackList").innerHTML = '<p class="muted">Your feedback will appear here after analysis.</p>';
}
function startTimer() {
  clearInterval(timerInterval); secondsLeft = 120; updateTimer();
  timerInterval = setInterval(() => {
    secondsLeft--; updateTimer();
    if (secondsLeft <= 0) { clearInterval(timerInterval); stopRecognition(); setStatus("Time mudinjiduchu. Answer analyse pannalaam.", "analysisStatus"); }
  }, 1000);
}
function updateTimer() {
  $("timer").textContent = `${String(Math.floor(secondsLeft/60)).padStart(2,"0")}:${String(secondsLeft%60).padStart(2,"0")}`;
}
function speakQuestion() {
  if (!("speechSynthesis" in window)) return setStatus("Indha browser-la text-to-speech support illa.", "analysisStatus");
  speechSynthesis.cancel();
  const utterance = new SpeechSynthesisUtterance($("question").textContent);
  utterance.lang = $("language").value;
  speechSynthesis.speak(utterance);
}
function setupRecognition() {
  const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition;
  if (!SpeechRecognition) return null;
  const rec = new SpeechRecognition();
  rec.continuous = true; rec.interimResults = true; rec.maxAlternatives = 1;
  rec.lang = $("language").value;
  rec.onstart = () => { isListening = true; $("recordingStatus").textContent = "Listening... speak now"; $("startAnswerBtn").disabled = true; $("stopAnswerBtn").disabled = false; };
  rec.onresult = (event) => {
    let interim = "";
    for (let i=event.resultIndex; i<event.results.length; i++) {
      const transcript = event.results[i][0].transcript;
      if (event.results[i].isFinal) finalTranscript += transcript + " ";
      else interim += transcript;
    }
    $("answerText").value = (finalTranscript + interim).trim();
  };
  rec.onerror = (event) => { $("recordingStatus").textContent = "Mic issue: " + event.error; };
  rec.onend = () => {
    isListening = false; $("startAnswerBtn").disabled = false; $("stopAnswerBtn").disabled = true;
    if ($("recordingStatus").textContent === "Listening... speak now") $("recordingStatus").textContent = "Recording stopped";
  };
  return rec;
}
function startRecognition() {
  if (!recognition) recognition = setupRecognition();
  if (!recognition) return setStatus("Speech recognition support illa. Chrome browser use pannu; answer type pannalaam.", "recordingStatus");
  try {
    recognition.lang = $("language").value;
    finalTranscript = $("answerText").value.trim() ? $("answerText").value.trim() + " " : "";
    recognition.start();
  } catch(e) { setStatus("Mic already active illa na page refresh panni try pannu.", "recordingStatus"); }
}
function stopRecognition() {
  if (recognition && isListening) recognition.stop();
  $("startAnswerBtn").disabled = false; $("stopAnswerBtn").disabled = true;
}
async function analyseAnswer() {
  const q = currentQuestions[currentIndex], answer = $("answerText").value.trim();
  if (!q) return;
  if (!answer) return setStatus("First answer type pannu illa microphone use pannu.", "analysisStatus");
  try {
    stopRecognition();
    setStatus("Answer analyse pannitu irukken...", "analysisStatus");
    const data = await api("/api/analyse", {method:"POST", body:JSON.stringify({
      question:q.question, answer, sample_answer:q.sample_answer || "",
      role:$("role").selectedOptions[0].textContent, difficulty:$("difficulty").value,
      session_number:Number($("session").value), save_consent:$("saveConsent").checked
    })});
    $("overallScore").textContent = data.overall_score;
    [["relevance",data.relevance_score],["keyword",data.keyword_score],["completeness",data.completeness_score]].forEach(([k,v]) => {
      $(k+"Score").textContent = v + "%"; $(k+"Bar").style.width = v + "%";
    });
    const feedback = data.feedback.map(x => `<p>• ${escapeHtml(x)}</p>`).join("");
    const matched = data.matched_keywords.length ? data.matched_keywords.join(", ") : "None detected";
    const missing = data.missing_keywords.length ? data.missing_keywords.join(", ") : "No major missing terms detected";
    $("feedbackList").innerHTML = `${feedback}<p><b>Matched concepts:</b> ${escapeHtml(matched)}</p><p><b>Concepts to add:</b> ${escapeHtml(missing)}</p>`;
    setStatus(data.disclaimer + (data.saved ? " Saved." : ($("saveConsent").checked ? " Saved to local history." : " Not saved.")), "analysisStatus");
    if ($("saveConsent").checked) await refreshDashboard();
  } catch(e) { setStatus(e.message, "analysisStatus"); }
}
function nextQuestion() {
  if (!currentQuestions.length) return;
  if (currentIndex < currentQuestions.length - 1) { currentIndex++; showQuestion(); }
  else { clearInterval(timerInterval); setStatus("Session complete! Dashboard check pannu.", "analysisStatus"); refreshDashboard(); }
}
async function refreshDashboard() {
  try {
    const d = await api("/api/dashboard");
    $("savedAnswers").textContent = d.answers_saved; $("averageScore").textContent = d.average_score; $("bestScore").textContent = d.best_score;
    const h = await api("/api/history?limit=10");
    $("historyList").innerHTML = h.history.length ? h.history.map(x =>
      `<div class="history-item"><div><b>${escapeHtml(x.role)}</b><br><span>${escapeHtml(x.difficulty)} · Session ${x.session_number} · ${escapeHtml(x.question.slice(0,90))}</span></div><strong>${Math.round(x.overall_score)}%</strong></div>`
    ).join("") : '<p class="muted">No saved answers yet.</p>';
  } catch(e) { console.error(e); }
}
async function toggleCamera() {
  if (cameraStream) {
    cameraStream.getTracks().forEach(t=>t.stop()); cameraStream=null;
    $("cameraPreview").srcObject=null; $("cameraStatus").textContent="Camera off"; $("cameraBtn").textContent="Enable camera"; return;
  }
  try {
    cameraStream = await navigator.mediaDevices.getUserMedia({video:true,audio:false});
    $("cameraPreview").srcObject=cameraStream; $("cameraStatus").textContent="Camera active (preview only)";
    $("cameraBtn").textContent="Turn camera off";
  } catch(e) { $("cameraStatus").textContent="Camera permission denied or unavailable"; }
}
$("role").addEventListener("change", loadSessions);
$("difficulty").addEventListener("change", loadSessions);
$("startBtn").addEventListener("click", startInterview);
$("speakBtn").addEventListener("click", speakQuestion);
$("startAnswerBtn").addEventListener("click", startRecognition);
$("stopAnswerBtn").addEventListener("click", stopRecognition);
$("analyzeBtn").addEventListener("click", analyseAnswer);
$("nextBtn").addEventListener("click", nextQuestion);
$("refreshDashboard").addEventListener("click", refreshDashboard);
$("cameraBtn").addEventListener("click", toggleCamera);
$("language").addEventListener("change", () => { if (recognition && isListening) { stopRecognition(); recognition=null; } });
window.addEventListener("beforeunload", () => { stopRecognition(); if(cameraStream) cameraStream.getTracks().forEach(t=>t.stop()); });
loadRoles(); refreshDashboard();
