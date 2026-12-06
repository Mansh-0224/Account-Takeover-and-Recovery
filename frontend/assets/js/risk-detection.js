document.addEventListener("DOMContentLoaded", async () => {
    const select = document.getElementById("account-select");
    const root = document.getElementById("risk-detection-root");
    let current;
    try { current = await apiGet("/api/auth/me"); }
    catch (_) { root.textContent = "Could not load the signed-in account."; return; }

    const isAdmin = current.role === "TENANT_ADMIN" || current.role === "SECURITY_ADMIN";
    let users;
    try { users = isAdmin ? await apiGet("/api/users") : [current]; }
    catch (_) { root.textContent = "Could not load accounts from the backend."; return; }
    if (!users.length) { select.innerHTML = "<option>No accounts in this tenant</option>"; return; }

    if (!isAdmin) select.hidden = true;
    else select.innerHTML = users.map(u => `<option value="${esc(u.id)}">${esc(u.fullName || u.email)}</option>`).join("");

    async function render(userId) {
        root.innerHTML = '<p class="hint">Loading risk history…</p>';
        const query = isAdmin ? "?userId=" + encodeURIComponent(userId) : "";
        let assessments;
        try { assessments = await apiGet("/api/risk-assessments" + query); }
        catch (error) {
            root.innerHTML = `<p class="hint" style="color:var(--high);">${esc(error.message || "Could not load risk history.")}</p>`;
            return;
        }
        let profile = null, health = null;
        if (isAdmin) {
            [profile, health] = await Promise.all([
                apiGet(`/api/risk-intelligence/users/${encodeURIComponent(userId)}/profile`).catch(() => null),
                apiGet("/api/risk-intelligence/model-health").catch(() => null)
            ]);
        }
        if (!assessments.length) {
            root.innerHTML = `<div class="card"><p class="hint">There are no risk assessments recorded for this account yet. Assessments are created after successful credentials reach login risk analysis.</p></div>${profileMarkup(profile, health)}`;
            return;
        }
        const latest = assessments[0];
        const score = Math.max(0, Math.min(100, latest.score || 0));
        const radius = 46, circumference = 2 * Math.PI * radius;
        const offset = circumference * (1 - score / 100);
        const color = latest.riskLevel === "HIGH" ? "var(--high)" : latest.riskLevel === "MEDIUM" ? "var(--medium)" : "var(--low)";
        const signals = latest.signals || [];
        const signalRows = signals.length ? signals.map(s => `<div class="signal-chip"><div class="signal-title">${esc(signalLabel(s))}</div><div class="signal-points">+${esc(signalPoints(s))}</div></div>`).join("") : '<p class="hint">No configured factors were triggered.</p>';
        const history = assessments.slice(0, 20);
        const historyRows = history.map(a => `<tr>
          <td class="cell-muted">${esc(new Date(a.createdAt).toLocaleString())}</td>
          <td class="cell-muted">${esc(a.triggerType)}</td>
          <td class="mono">${esc(a.score)}</td>
          <td class="mono">${a.behavioralModelReady ? esc(a.behavioralAnomalyScore) + "/100" : "Not ready"}</td>
          <td>${esc(a.riskCategory || a.riskLevel)}</td>
          <td><span class="badge badge-${esc((a.riskLevel || "LOW").toLowerCase())}">${esc(a.riskLevel)}</span></td>
          <td>${esc(a.decision)}</td></tr>`).join("");
        const explanation = latest.explanation || "No explanation was recorded for this older assessment.";
        root.innerHTML = `
          <div class="grid grid-2">
            <section class="card"><div class="card-header"><h2>Assessment explanation</h2><span class="hint">${signals.length} triggered factors</span></div>
              <div style="display:flex;flex-direction:column;gap:.55rem;">${signalRows}</div>
              <p class="mt-lg">${esc(explanation)}</p>
              <p class="hint">${esc(latest.recommendedAction || "No recommendation recorded.")}</p>
            </section>
            <section class="card"><div class="card-header"><h2>Hybrid risk assessment</h2></div>
              <div class="risk-ring-wrap" style="margin-bottom:1rem;"><svg width="110" height="110" viewBox="0 0 100 100" role="img" aria-label="Risk score ${score} out of 100">
                <circle cx="50" cy="50" r="${radius}" fill="none" stroke="var(--surface-raised)" stroke-width="9"/>
                <circle cx="50" cy="50" r="${radius}" fill="none" stroke="${color}" stroke-width="9" stroke-linecap="round" stroke-dasharray="${circumference}" stroke-dashoffset="${offset}" transform="rotate(-90 50 50)"/>
                <text x="50" y="57" text-anchor="middle" font-size="24" font-weight="700" fill="var(--ink)">${score}</text></svg>
                <div><div class="risk-ring-value" style="color:${color}">${esc(latest.riskCategory || latest.riskLevel)}</div><div class="risk-ring-label">${esc(new Date(latest.createdAt).toLocaleString())}</div></div>
              </div>
              <div class="kv-list">
                <div class="kv-row"><span class="k">Rule score</span><span>${esc(latest.ruleBasedScore ?? "—")}/100</span></div>
                <div class="kv-row"><span class="k">Behaviour deviation</span><span>${esc(latest.behavioralDeviationScore ?? "—")}/100</span></div>
                <div class="kv-row"><span class="k">ML anomaly score</span><span>${latest.behavioralModelReady ? esc(latest.behavioralAnomalyScore) + "/100" : "Model unavailable or learning"}</span></div>
                <div class="kv-row"><span class="k">Evidence quality</span><span>${esc(latest.evidenceQuality || "LOW")}</span></div>
                <div class="kv-row"><span class="k">Recommended action</span><span>${esc(latest.decision)}</span></div>
                <div class="kv-row"><span class="k">Model version</span><span>${esc(latest.modelVersion || "legacy")}</span></div>
              </div>
              <p class="hint mt-lg">The model score is an anomaly score, not an account-takeover probability. Location is not inferred from IP addresses.</p>
              <a href="user-detail.html?id=${encodeURIComponent(userId)}" class="btn btn-sm mt-lg">View account &rarr;</a>
            </section>
          </div>
          <section class="card mt-lg"><div class="card-header"><h2>Risk over time</h2><span class="hint">Recorded assessments only</span></div>${scoreChart(history)}
            <div class="table-wrap"><table><thead><tr><th>When</th><th>Trigger</th><th>Score</th><th>ML anomaly</th><th>Classification</th><th>Rule level</th><th>Decision</th></tr></thead><tbody>${historyRows}</tbody></table></div>
          </section>${profileMarkup(profile, health)}`;
    }

    select.addEventListener("change", () => render(select.value));
    render(isAdmin ? select.value = users[0].id : current.id);
});

function profileMarkup(profile, health) {
    if (!profile && !health) return "";
    const status = health ? `<p class="hint">${health.enabled ? "Enabled" : "Disabled"} · ${esc(health.algorithm)} · minimum ${esc(health.minimumTrainingSamples)} clean samples · threshold ${esc(health.anomalyThresholdScore)}/100. ${esc(health.limitation)}</p>` : "";
    const summary = profile ? `<div class="kv-list"><div class="kv-row"><span class="k">Trusted login samples</span><span>${esc(profile.trainingSamples)} / ${esc(profile.minimumSamples)}</span></div><div class="kv-row"><span class="k">Distinct devices</span><span>${esc(profile.knownDevices)}</span></div><div class="kv-row"><span class="k">Distinct networks</span><span>${esc(profile.knownNetworks)}</span></div><div class="kv-row"><span class="k">Profile state</span><span>${profile.ready ? "Ready" : "Collecting history"}</span></div></div>` : "";
    return `<section class="card mt-lg"><div class="card-header"><h2>Behavior profile</h2><span class="hint">Administrator view</span></div>${summary}${status}</section>`;
}

function scoreChart(rows) {
    const chronological = [...rows].reverse();
    if (chronological.length < 2) return '<p class="hint">At least two recorded assessments are needed to show a trend.</p>';
    const points = chronological.map((a, i) => `${10 + i * 280 / (chronological.length - 1)},${90 - Math.max(0, Math.min(100, a.score || 0)) * .75}`).join(" ");
    return `<svg viewBox="0 0 300 100" role="img" aria-label="Risk assessment scores over time" style="width:100%;max-height:130px"><line x1="10" y1="90" x2="290" y2="90" stroke="currentColor" opacity=".25"/><line x1="10" y1="15" x2="10" y2="90" stroke="currentColor" opacity=".25"/><polyline points="${points}" fill="none" stroke="var(--medium)" stroke-width="2.5"/>${points.split(" ").map(p => { const [x,y]=p.split(","); return `<circle cx="${x}" cy="${y}" r="3" fill="var(--medium)"/>`; }).join("")}</svg>`;
}

function signalLabel(name) { return String(name).replace(/_/g, " ").toLowerCase().replace(/\b\w/g, c => c.toUpperCase()); }
function signalPoints(name) { return { NEW_DEVICE: 20, MULTIPLE_FAILED_LOGINS: 20, PASSWORD_CHANGED: 30, SUSPICIOUS_SESSION: 25, TOKEN_REPLAY: 50, BEHAVIORAL_ANOMALY: 15 }[name] || "advisory"; }
function esc(value) { return String(value ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c])); }
