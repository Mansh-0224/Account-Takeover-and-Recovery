document.addEventListener("DOMContentLoaded", async () => {
    const select = document.getElementById("account-select");
    const detail = document.getElementById("containment-detail");
    const message = document.getElementById("containment-message");
    let users = [];
    let incidents = [];
    let canContain = false;

    try {
        const [current, tenantUsers, tenantIncidents] = await Promise.all([
            apiGet("/api/auth/me"), apiGet("/api/users"), apiGet("/api/incidents")
        ]);
        users = tenantUsers;
        incidents = tenantIncidents;
        canContain = current.role === "TENANT_ADMIN" || current.role === "SECURITY_ADMIN";
    } catch (error) {
        message.textContent = "Couldn’t load tenant accounts. Check your session and backend connection.";
        return;
    }

    if (!users.length) {
        message.textContent = "There are no accounts in this tenant.";
        select.disabled = true;
        return;
    }

    message.textContent = "Account status and incident details are loaded from the backend.";
    select.innerHTML = users.map(user => `<option value="${escapeHtmlContainment(user.id)}">${escapeHtmlContainment(user.fullName || user.email)} — ${escapeHtmlContainment(user.status)}</option>`).join("");

    async function renderAccount(userId) {
        const user = users.find(candidate => candidate.id === userId);
        if (!user) return;
        detail.innerHTML = '<div class="card"><p class="hint">Loading account details…</p></div>';
        let assessments = [];
        try {
            assessments = await apiGet("/api/risk-assessments?userId=" + encodeURIComponent(userId));
        } catch (error) {
            detail.innerHTML = `<div class="card"><p class="hint" style="color:var(--high);">Couldn’t load risk details: ${escapeHtmlContainment(error.message)}</p></div>`;
            return;
        }

        const accountIncidents = incidents.filter(incident => incident.userId === userId);
        const latestAssessment = assessments[0];
        const latestIncident = accountIncidents[0];
        const signals = latestAssessment && latestAssessment.signals.length
            ? latestAssessment.signals.map(signal => `<div class="signal-chip"><div class="signal-title">${escapeHtmlContainment(signalLabelContainment(signal))}</div><div class="signal-points">${containmentSignalPoints(signal)}</div></div>`).join("")
            : '<p class="hint">No risk signals are recorded for this account.</p>';
        const incidentHtml = latestIncident
            ? `<p><strong>${escapeHtmlContainment(latestIncident.status)}</strong> · ${escapeHtmlContainment(latestIncident.severity)} · score ${latestIncident.riskScore}</p><p class="hint">${escapeHtmlContainment(latestIncident.description || "No description recorded.")}</p><p class="hint">Created ${new Date(latestIncident.createdAt).toLocaleString()}</p><a class="btn btn-sm" href="incidents.html">Open incident workflow</a>`
            : '<p class="hint">No incident is recorded for this account.</p>';
        const containButton = canContain && user.status === "ACTIVE"
            ? '<button id="contain-account-btn" class="btn btn-sm btn-danger" type="button">Contain account and revoke sessions</button>'
            : canContain ? '<span class="hint">Only active accounts can be manually contained.</span>' : '<span class="hint">Tenant/security admin access is required for containment.</span>';

        detail.innerHTML = `
          <div class="grid grid-2">
            <section class="card">
              <div class="detail-header" style="margin-bottom:0;">
                <div class="detail-avatar">${escapeHtmlContainment(initialsContainment(user.fullName || user.email))}</div>
                <div style="flex:1;min-width:180px;">
                  <div class="detail-name">${escapeHtmlContainment(user.fullName || user.email)}</div>
                  <div class="detail-email">${escapeHtmlContainment(user.email)}</div>
                </div>
                <span class="badge badge-neutral">${escapeHtmlContainment(user.status)}</span>
              </div>
              <div class="card-header mt-lg"><h2>Latest risk signals</h2><span class="hint">${latestAssessment ? `Score ${latestAssessment.score} · ${escapeHtmlContainment(latestAssessment.riskLevel)}` : "No assessment"}</span></div>
              ${signals}
              ${latestAssessment ? `<p class="hint mt-lg">Behavior model: ${latestAssessment.behavioralModelReady ? `${latestAssessment.behavioralAnomalyScore}/100` : "Learning baseline"}</p>` : ""}
            </section>
            <section class="card">
              <div class="card-header"><h2>Containment</h2></div>
              <p class="hint">Containment locks the account, revokes its active sessions, records a security event, and opens or updates an incident.</p>
              <div class="mt-lg">${containButton}</div>
              <div class="card-header mt-lg"><h2>Latest incident</h2></div>
              ${incidentHtml}
            </section>
          </div>`;

        const button = document.getElementById("contain-account-btn");
        if (button) {
            button.addEventListener("click", async () => {
                if (!window.confirm(`Contain ${user.fullName || user.email} and revoke all of their active sessions?`)) return;
                button.disabled = true;
                try {
                    const incident = await apiPost("/api/containment/users/" + encodeURIComponent(user.id));
                    user.status = "CONTAINED";
                    const existingIndex = incidents.findIndex(item => item.id === incident.id);
                    if (existingIndex >= 0) incidents[existingIndex] = incident;
                    else incidents.unshift(incident);
                    message.textContent = "Account contained; active sessions were revoked and the incident was recorded.";
                    await renderAccount(userId);
                } catch (error) {
                    message.textContent = "Containment failed: " + error.message;
                    button.disabled = false;
                }
            });
        }
    }

    select.addEventListener("change", () => renderAccount(select.value));
    await renderAccount(select.value);
});

function containmentSignalPoints(signal) {
    const points = { NEW_DEVICE: 20, MULTIPLE_FAILED_LOGINS: 20, PASSWORD_CHANGED: 30,
        SUSPICIOUS_SESSION: 25, TOKEN_REPLAY: 50, BEHAVIORAL_ANOMALY: "advisory" };
    if (points[signal] === undefined) return "legacy; not scored";
    return typeof points[signal] === "number" ? `+${points[signal]} rule points` : points[signal];
}

function signalLabelContainment(signal) {
    return signal === "UNUSUAL_LOCATION" ? "Legacy location signal (not generated)" : signal.replace(/_/g, " ");
}

function escapeHtmlContainment(value) {
    return String(value).replace(/[&<>"']/g, character => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[character]));
}

function initialsContainment(name) {
    return name.split(/[\s@.]+/).filter(Boolean).slice(0, 2).map(part => part[0].toUpperCase()).join("");
}
