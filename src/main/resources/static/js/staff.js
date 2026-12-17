let currentStaffAppointmentsPage = 0;
const STAFF_APPOINTMENTS_PAGE_SIZE = 5;

function getStaffStatusBadgeClass(status) {
    const s = String(status ?? "").toUpperCase();
    if (s.includes("CANCEL")) return "status-badge badge-cancelled";
    if (s.includes("NO_SHOW")) return "status-badge badge-noshow";
    if (s.includes("COMPLET")) return "status-badge badge-completed";
    if (s.includes("CONFIRM")) return "status-badge badge-confirmed";
    return "status-badge badge-active";
}

function getNextStatusOptions(status) {
    const s = String(status ?? "").toUpperCase();
    if (s === "BOOKED") return ["CONFIRMED", "COMPLETED", "NO_SHOW", "CANCELLED"];
    if (s === "CONFIRMED") return ["COMPLETED", "NO_SHOW", "CANCELLED"];
    return [];
}

async function loadStaffDashboard() {
    const refreshBtn = document.getElementById("staff-refresh-btn");
    if (refreshBtn && !refreshBtn.dataset.bound) {
        refreshBtn.dataset.bound = "true";
        refreshBtn.addEventListener("click", async () => {
            clearAlert();
            await loadStaffAvailability();
            await loadStaffAppointments(currentStaffAppointmentsPage);
        });
    }

    await loadStaffAvailability();
    await loadStaffAppointments(0);
}

async function loadStaffAvailability() {
    const container = document.getElementById("staff-availability-list");
    container.innerHTML = `<p class="muted">Loading your availability...</p>`;

    try {
        const slots = await apiRequest("/api/staff/availability/my");
        renderSlotChips(container, slots);
    } catch (err) {
        container.innerHTML = `<p class="muted">Failed to load availability slots.</p>`;
        showAlert(err.message, "error");
    }
}

async function loadStaffAppointments(page = 0) {
    currentStaffAppointmentsPage = Math.max(0, page);
    const listEl = document.getElementById("staff-appointments-list");
    listEl.innerHTML = `<p class="muted">Loading assigned appointments...</p>`;

    try {
        const data = await apiRequest(
            `/api/appointments/staff?page=${currentStaffAppointmentsPage}&size=${STAFF_APPOINTMENTS_PAGE_SIZE}&sort=appointmentDate,desc&sort=startTime,desc`
        );
        const { content, number, totalPages, totalElements } = getPageMeta(data);

        if (content.length === 0) {
            listEl.innerHTML = `<p class="muted">No appointments assigned yet.</p>`;
            return;
        }

        const rows = content.map(a => {
            const nextStatuses = getNextStatusOptions(a.status);
            const actionHtml = nextStatuses.length > 0
                ? `
                    <form class="staff-status-form" data-id="${escapeHtml(a.id)}">
                        <select name="status" aria-label="New status for appointment ${escapeHtml(a.id)}">
                            ${nextStatuses.map(st => `<option value="${st}">${st.replace("_", " ")}</option>`).join("")}
                        </select>
                        <button type="submit" class="btn-primary btn-sm">Update</button>
                    </form>
                `
                : `<span class="muted">&mdash;</span>`;

            return `
                <tr>
                    <td>#${escapeHtml(a.id)}</td>
                    <td>${escapeHtml(a.patientName)} <small class="muted">(#${escapeHtml(a.patientId)})</small></td>
                    <td>${escapeHtml(a.serviceName)}</td>
                    <td>${escapeHtml(a.appointmentDate)}</td>
                    <td>${escapeHtml(formatTime(a.startTime))} - ${escapeHtml(formatTime(a.endTime))}</td>
                    <td><span class="${getStaffStatusBadgeClass(a.status)}">${escapeHtml(String(a.status).replace("_", " "))}</span></td>
                    <td>${actionHtml}</td>
                </tr>
            `;
        }).join("");

        listEl.innerHTML = `
            <div class="table-wrap">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>ID</th>
                            <th>Patient</th>
                            <th>Service</th>
                            <th>Date</th>
                            <th>Time</th>
                            <th>Status</th>
                            <th>Update Status</th>
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>
            <div class="pagination">
                <button type="button" id="staff-prev-page-btn" class="btn-secondary btn-sm" ${number <= 0 ? "disabled" : ""}>Previous</button>
                <span class="muted">Page ${number + 1} of ${Math.max(1, totalPages)} (${totalElements} total)</span>
                <button type="button" id="staff-next-page-btn" class="btn-secondary btn-sm" ${number + 1 >= totalPages ? "disabled" : ""}>Next</button>
            </div>
        `;

        document.getElementById("staff-prev-page-btn").addEventListener("click", () => {
            loadStaffAppointments(number - 1);
        });
        document.getElementById("staff-next-page-btn").addEventListener("click", () => {
            loadStaffAppointments(number + 1);
        });

        listEl.querySelectorAll(".staff-status-form").forEach(form => {
            form.addEventListener("submit", async (e) => {
                e.preventDefault();
                clearAlert();
                const id = form.dataset.id;
                const status = form.elements.status.value;
                const btn = form.querySelector("button[type='submit']");

                if ((status === "CANCELLED" || status === "NO_SHOW")
                    && !confirm(`Mark appointment #${id} as ${status.replace("_", " ")}?`)) {
                    return;
                }

                btn.disabled = true;
                try {
                    const updated = await apiRequest(`/api/appointments/${encodeURIComponent(id)}/status`, {
                        method: "PATCH",
                        body: JSON.stringify({ status })
                    });
                    showAlert(
                        `Appointment #${updated.id} updated to ${String(updated.status).replace("_", " ")}.`,
                        "success"
                    );
                    await loadStaffAppointments(currentStaffAppointmentsPage);
                } catch (err) {
                    showAlert(err.message, "error");
                } finally {
                    btn.disabled = false;
                }
            });
        });
    } catch (err) {
        listEl.innerHTML = `<p class="muted">Failed to load assigned appointments.</p>`;
        showAlert(err.message, "error");
    }
}

window.loadStaffDashboard = loadStaffDashboard;