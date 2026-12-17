const API_BASE = "";

function getToken() {
    return localStorage.getItem("slotwise_token");
}

function showAlert(message, type = "error") {
    const box = document.getElementById("alert-box");
    box.textContent = message;
    box.className = `alert ${type}`;
}

function clearAlert() {
    const box = document.getElementById("alert-box");
    box.textContent = "";
    box.className = "alert hidden";
}

function escapeHtml(value) {
    return String(value ?? "")
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

function formatTime(timeStr) {
    return String(timeStr ?? "").slice(0, 5);
}

function toApiTime(timeStr) {
    const clean = String(timeStr ?? "").trim();
    return /^\d{2}:\d{2}$/.test(clean) ? `${clean}:00` : clean;
}

function renderSlotChips(container, slots) {
    if (!Array.isArray(slots) || slots.length === 0) {
        container.innerHTML = `<p class="muted">No availability slots configured for this staff ID.</p>`;
        return;
    }

    const staffName = slots[0]?.staffName;
    const header = staffName
        ? `<p class="hint" style="margin-bottom: 6px;">Staff: <strong>${escapeHtml(staffName)}</strong></p>`
        : "";

    container.innerHTML = `
        ${header}
        <div class="slot-list">
            ${slots.map(slot => {
        const inactive = slot.active === false;
        return `
                    <span class="slot-chip${inactive ? " inactive" : ""}">
                        ${escapeHtml(slot.dayOfWeek)} &middot; ${escapeHtml(formatTime(slot.startTime))} - ${escapeHtml(formatTime(slot.endTime))}${inactive ? " (Inactive)" : ""}
                    </span>
                `;
    }).join("")}
        </div>
    `;
}

async function apiRequest(path, options = {}) {
    const headers = {
        "Content-Type": "application/json",
        ...(options.headers || {})
    };
    const token = getToken();
    if (token) {
        headers["Authorization"] = `Bearer ${token}`;
    }

    const res = await fetch(`${API_BASE}${path}`, { ...options, headers });

    if (res.status === 204) {
        return null;
    }

    const data = await res.json().catch(() => ({}));

    if (!res.ok) {
        let message = data.message || data.error || `Request failed (${res.status})`;
        if (data.validationErrors && typeof data.validationErrors === "object") {
            const details = Object.values(data.validationErrors).filter(Boolean).join(" | ");
            if (details) {
                message = details;
            }
        }
        const err = new Error(message);
        err.status = res.status;
        err.data = data;
        throw err;
    }

    return data;
}