document.addEventListener("DOMContentLoaded", loadDashboard);

async function loadDashboard() {
    const recentEvents = document.getElementById("recent-events");
    const riskOverview = document.getElementById("risk-overview");
    const incidentBody = document.getElementById("dashboard-incidents");
    const since24h = Date.now() - 24 * 60 * 60 * 1000;
    const since7d = Date.now() - 7 * 24 * 60 * 60 * 1000;

    const results = await Promise.allSettled([
        apiGet("/api/users"),
        apiGet("/api/incidents"),
        apiGet("/api/risk-assessments"),
        apiGet("/api/security-events?page=0&size=10")
    ]);
    const [usersResult, incidentsResult, assessmentsResult, eventsResult] = results;
    const users = valueOrEmpty(usersResult);
    const incidents = valueOrEmpty(incidentsResult);
    const assessments = valueOrEmpty(assessmentsResult);
    const eventsPage = eventsResult.status === "fulfilled" ? eventsResult.value : null;
    const events = eventsPage && Array.isArray(eventsPage.content) ? eventsPage.content : [];

    setMetric("metric-users", usersResult, users.length);
    setMetric("metric-contained", usersResult, users.filter(user => user.status === "CONTAINED").length);

    const activeIncidents = incidents.filter(incident => !["CLOSED", "RECOVERED"].includes(incident.status));
    setMetric("metric-incidents", incidentsResult, activeIncidents.length);

    const recentAssessments = assessments.filter(item => Date.parse(item.createdAt) >= since7d);
    const highRiskRecent = assessments.filter(item =>
        Date.parse(item.createdAt) >= since24h && item.score >= 70);
    setMetric("metric-high-risk", assessmentsResult, highRiskRecent.length);
    setMetric("metric-assessments", assessmentsResult, recentAssessments.length);
    setMetric("metric-events", eventsResult, events.length);

    renderEvents(recentEvents, events, users, eventsResult);
    renderRiskOverview(riskOverview, recentAssessments, assessmentsResult);
    renderIncidents(incidentBody, activeIncidents, users, incidentsResult);
}

function valueOrEmpty(result) {
    return result.status === "fulfilled" && Array.isArray(result.value) ? result.value : [];
}

function setMetric(id, result, value) {
    const element = document.getElementById(id);
    if (!element) return;
    element.textContent = result.status === "fulfilled" ? String(value) : "—";
    if (result.status === "rejected") element.title = "Could not load this value from the backend.";
}

function renderEvents(container, events, users, result) {
    if (result.status === "rejected") {
        container.innerHTML = '<p class="hint">Recent events could not be loaded.</p>';
        return;
    }
    if (!events.length) {
        container.innerHTML = '<p class="hint">No security events are recorded yet.</p>';
        return;
    }
    const userNames = new Map(users.map(user => [user.id, user.fullName || user.email]));
    container.innerHTML = events.map(event => {
        const highSeverity = ["HIGH", "CRITICAL"].includes(event.severity);
        const user = userNames.get(event.userId) || (event.userId ? "Account" : "System");
        return `<div class="timeline-item"><div class="timeline-dot${highSeverity ? " dot-high" : ""}"></div><div>` +
            `<div class="timeline-text"><strong>${escapeDashboard(event.eventType)}</strong> — ${escapeDashboard(user)}</div>` +
            `<div class="timeline-time">${escapeDashboard(formatDashboardTime(event.timestamp))} · ${escapeDashboard(event.severity)}</div></div></div>`;
    }).join("");
}

function renderRiskOverview(container, assessments, result) {
    if (result.status === "rejected") {
        container.innerHTML = '<p class="hint">Assessment history could not be loaded.</p>';
        return;
    }
    if (!assessments.length) {
        container.innerHTML = '<p class="hint">No assessments in the last seven days.</p>';
        return;
    }
    const groups = [
        { label: "Low", level: "LOW", color: "var(--low)" },
        { label: "Medium", level: "MEDIUM", color: "var(--medium)" },
        { label: "High", level: "HIGH", color: "var(--high)" }
    ];
    const counts = groups.map(group => assessments.filter(item => item.riskLevel === group.level).length);
    const max = Math.max(1, ...counts);
    container.innerHTML = groups.map((group, index) => {
        const count = counts[index];
        const width = count === 0 ? 0 : Math.max(4, Math.round(count / max * 100));
        return `<div class="bar-row"><div class="bar-label">${group.label}</div><div class="bar-track">` +
            `<div class="bar-fill" style="width:${width}%;background:${group.color}"></div></div><div class="bar-count">${count}</div></div>`;
    }).join("") + `<p class="hint" style="margin-top:.75rem;">${assessments.length} assessment(s), last 7 days, within your authorized history.</p>`;
}

function renderIncidents(container, incidents, users, result) {
    if (result.status === "rejected") {
        container.innerHTML = '<tr><td colspan="8" class="cell-muted">Incidents could not be loaded.</td></tr>';
        return;
    }
    if (!incidents.length) {
        container.innerHTML = '<tr><td colspan="8" class="cell-muted">No active incidents.</td></tr>';
        return;
    }
    const accountDetails = new Map(users.map(user => [user.id, user]));
    container.innerHTML = incidents.slice(0, 5).map(incident => {
        const account = accountDetails.get(incident.userId);
        const riskTone = incident.riskScore >= 70 ? "critical" : incident.riskScore >= 40 ? "medium" : "low";
        const statusTone = incident.status === "CONTAINED" ? "high" : incident.status === "INVESTIGATING" ? "medium" : "neutral";
        return `<tr><td class="mono cell-primary"><a href="incidents.html" style="color:inherit;text-decoration:none;">${escapeDashboard(incident.id)}</a></td>` +
            `<td>${escapeDashboard(account?.fullName || account?.email || "Account")}</td><td class="cell-muted">${escapeDashboard(account?.tenantName || "Current tenant")}</td>` +
            `<td class="cell-muted">${escapeDashboard(incident.type)}</td>` +
            `<td class="mono">${Number(incident.riskScore) || 0}</td><td><span class="badge badge-${riskTone}">${escapeDashboard(incident.severity)}</span></td>` +
            `<td><span class="badge badge-${statusTone}">${escapeDashboard(incident.status)}</span></td>` +
            `<td class="cell-muted">${escapeDashboard(formatDashboardTime(incident.createdAt))}</td></tr>`;
    }).join("");
}

function formatDashboardTime(value) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? "Time unavailable" : date.toLocaleString();
}

function escapeDashboard(value) {
    return String(value ?? "").replace(/[&<>"']/g, character => ({
        "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
    }[character]));
}
