/**
 * Reads ?id= from the URL and fetches that one user from the real backend.
 * If the id belongs to a different tenant than the logged-in session, the
 * backend returns 404 — this page just shows that as "account not found",
 * which is exactly the point: it should look identical to an id that never
 * existed at all (see docs/06-threat-scenarios.md, TS-6).
 *
 * Account information, risk assessments, authentication events, and active
 * sessions are loaded from tenant-scoped backend endpoints.
 */
document.addEventListener("DOMContentLoaded", async () => {
    const params = new URLSearchParams(window.location.search);
    const id = params.get("id");
    const errorBox = document.getElementById("detail-load-error");

    if (!id) {
        showError("No account id was given in the link.");
        return;
    }

    try {
        const user = await apiGet("/api/users/" + encodeURIComponent(id));
        render(user);
        await Promise.all([renderRisk(id), renderLoginHistory(id), renderAccountSessions(id)]);
    } catch (error) {
        showError(error.status === 404
            ? "No account found for this id. It may belong to a different tenant, or the link is out of date."
            : "Couldn\u2019t load this account from the backend.");
    }

    async function renderRisk(userId) {
        const scoreBody = document.getElementById("risk-score-body");
        const scoreHint = document.getElementById("risk-score-hint");
        const signalsBody = document.getElementById("risk-signals-body");
        const signalsHint = document.getElementById("risk-signals-hint");

        let assessments = [];
        try {
            assessments = await apiGet("/api/risk-assessments?userId=" + encodeURIComponent(userId));
        } catch (error) {
            scoreBody.innerHTML = '<p class="hint" style="color:var(--high);">Couldn\u2019t load risk data.</p>';
            signalsBody.innerHTML = "";
            return;
        }

        if (assessments.length === 0) {
            scoreHint.textContent = "no assessments yet";
            scoreBody.innerHTML = '<p class="hint">No risk assessments recorded yet. Log in as this user to generate one.</p>';
            signalsHint.textContent = "";
            signalsBody.innerHTML = "";
            return;
        }

        const latest = assessments[0];
        const pct = Math.max(0, Math.min(100, latest.score));
        const radius = 34, circumference = 2 * Math.PI * radius;
        const offset = circumference * (1 - pct / 100);
        const color = latest.riskLevel === "HIGH" ? "var(--high)" : latest.riskLevel === "MEDIUM" ? "var(--medium)" : "var(--low)";

        scoreHint.textContent = new Date(latest.createdAt).toLocaleString();
        scoreBody.innerHTML = `
          <div class="risk-ring-wrap">
            <svg width="88" height="88" viewBox="0 0 80 80">
              <circle cx="40" cy="40" r="${radius}" fill="none" stroke="var(--surface-raised)" stroke-width="8"/>
              <circle cx="40" cy="40" r="${radius}" fill="none" stroke="${color}" stroke-width="8" stroke-linecap="round"
                stroke-dasharray="${circumference}" stroke-dashoffset="${offset}" transform="rotate(-90 40 40)"/>
              <text x="40" y="45" text-anchor="middle" font-size="20" font-weight="700" fill="var(--ink)">${pct}</text>
            </svg>
            <div>
              <div class="risk-ring-value" style="color:${color}">${latest.riskLevel}</div>
              <div class="risk-ring-label">Decision: ${latest.decision} · triggered by ${latest.triggerType}</div>
              <div class="risk-ring-label">Behavior model: ${latest.behavioralModelReady ? latest.behavioralAnomalyScore + "/100" : "learning baseline"}</div>
            </div>
          </div>`;

        signalsHint.textContent = latest.signals.length + " triggered";
        signalsBody.innerHTML = latest.signals.length
            ? latest.signals.map(s => `<div class="signal-chip"><div><div class="signal-title">${signalLabelDetail(s)}</div></div><div class="signal-points">${signalPointsDetail(s)}</div></div>`).join("")
            : '<p class="hint">No signals triggered for the most recent assessment.</p>';
    }

    async function renderLoginHistory(userId) {
        const body = document.getElementById("login-history-rows");
        const hint = document.getElementById("login-history-hint");
        try {
            const page = await apiGet("/api/security-events?userId=" + encodeURIComponent(userId) + "&page=0&size=100");
            const logins = (page.content || []).filter(event => event.eventType === "LOGIN_SUCCESS" || event.eventType === "LOGIN_FAILURE");
            body.replaceChildren();
            hint.textContent = logins.length + " recent events";
            if (!logins.length) {
                body.append(tableMessage("No authentication events recorded."));
                return;
            }
            logins.slice(0, 20).forEach(event => {
                const row = document.createElement("tr");
                const outcome = document.createElement("td");
                const badge = document.createElement("span");
                badge.className = "badge badge-" + (event.eventType === "LOGIN_FAILURE" ? "high" : "low");
                badge.textContent = event.eventType === "LOGIN_FAILURE" ? "Failed" : "Success";
                outcome.append(badge);
                row.append(outcome, tableCell(event.device || "Unknown device"), tableCell(event.ip || "Unavailable"),
                    tableCell(event.timestamp ? new Date(event.timestamp).toLocaleString() : "Unavailable"));
                body.append(row);
            });
        } catch (error) {
            hint.textContent = "Unavailable";
            body.replaceChildren(tableMessage("Could not load authentication events."));
        }
    }

    async function renderAccountSessions(userId) {
        const body = document.getElementById("account-session-rows");
        const hint = document.getElementById("account-sessions-hint");
        try {
            const sessions = await apiGet("/api/users/" + encodeURIComponent(userId) + "/sessions");
            body.replaceChildren();
            hint.textContent = sessions.length + " active";
            if (!sessions.length) {
                body.append(tableMessage("No active sessions."));
                return;
            }
            sessions.forEach(session => {
                const row = document.createElement("tr");
                row.append(tableCell((session.sessionId || "").slice(0, 8)), tableCell(session.deviceId || "Unknown device"),
                    tableCell(session.ip || "Unavailable"), tableCell(session.status || "ACTIVE"));
                body.append(row);
            });
        } catch (error) {
            hint.textContent = "Unavailable";
            body.replaceChildren(tableMessage(error.status === 403
                ? "Administrator access is required to view another account's sessions."
                : "Could not load active sessions."));
        }
    }

    function tableCell(value) {
        const cell = document.createElement("td");
        cell.textContent = value;
        return cell;
    }

    function tableMessage(message) {
        const row = document.createElement("tr");
        const cell = tableCell(message);
        cell.colSpan = 4;
        cell.className = "cell-muted";
        row.append(cell);
        return row;
    }

    function showError(message) {
        document.getElementById("detail-name").textContent = "Account not found";
        errorBox.textContent = message;
        errorBox.style.display = "block";
    }

    function render(user) {
        const initials = (user.fullName || user.email).split(/\s+/).filter(Boolean).slice(0, 2).map(p => p[0].toUpperCase()).join("");
        document.getElementById("detail-avatar").textContent = initials;
        document.getElementById("detail-name").textContent = user.fullName || "(no name)";
        document.getElementById("detail-email").textContent = user.email;

        const statusBadge = document.getElementById("detail-status-badge");
        statusBadge.textContent = user.status.replace(/_/g, " ");
        statusBadge.className = "badge badge-" + user.status.toLowerCase();

        document.getElementById("detail-tenant").textContent = user.tenantName;
        document.getElementById("detail-role").textContent = roleLabel(user.role);
        document.getElementById("detail-created").textContent = new Date(user.createdAt).toLocaleString();
        document.getElementById("detail-id").textContent = user.id;

        const actionSlot = document.getElementById("detail-action-btn");
        const note = document.getElementById("detail-containment-note");
        const actions = document.getElementById("detail-containment-actions");

        if (user.status === "ACTIVE") {
            actionSlot.innerHTML = `<a href="containment.html" class="btn btn-sm btn-danger">Contain account</a>`;
            note.textContent = "This account is active. Suspicious activity can trigger automatic containment. The account owner can start recovery from the forgot-password page.";
            actions.innerHTML = `<a href="containment.html" class="btn btn-sm btn-danger">Go to containment</a>`;
        } else {
            actionSlot.innerHTML = `<a href="recovery.html" class="btn btn-sm btn-primary">Start recovery</a>`;
            note.textContent = "This account is " + user.status.replace(/_/g, " ").toLowerCase() + ". The account owner can use the forgot-password page to complete recovery.";
            actions.innerHTML = `<a href="recovery.html" class="btn btn-sm">Go to recovery</a>`;
        }
    }

    function roleLabel(role) {
        return role.replace(/_/g, " ").replace(/\w\S*/g, w => w.charAt(0).toUpperCase() + w.slice(1).toLowerCase());
    }
});

function signalLabelDetail(name) {
    if (name === "UNUSUAL_LOCATION") return "Legacy location signal (not generated)";
    return name.replace(/_/g, " ").toLowerCase().replace(/\b\w/g, c => c.toUpperCase());
}
function signalPointsDetail(name) {
    const points = { NEW_DEVICE: 20, MULTIPLE_FAILED_LOGINS: 20, PASSWORD_CHANGED: 30,
        SUSPICIOUS_SESSION: 25, TOKEN_REPLAY: 50, BEHAVIORAL_ANOMALY: "advisory" };
    if (points[name] === undefined) return "legacy; not scored";
    return typeof points[name] === "number" ? `+${points[name]} rule points` : points[name];
}
