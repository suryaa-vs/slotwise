let currentAppointmentsPage = 0;
const APPOINTMENTS_PAGE_SIZE = 5;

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

function getPageMeta(data) {
    const meta = data && data.page ? data.page : data || {};
    return {
        content: Array.isArray(data?.content) ? data.content : [],
        number: Number(meta.number ?? 0),
        totalPages: Number(meta.totalPages ?? 0),
        totalElements: Number(meta.totalElements ?? 0)
    };
}

function getStatusBadgeClass(status) {
    const s = String(status ?? "").toUpperCase();
    if (s.includes("CANCEL")) return "status-badge badge-cancelled";
    if (s.includes("COMPLET")) return "status-badge badge-completed";
    return "status-badge badge-active";
}

function canModifyAppointment(status) {
    const s = String(status ?? "").toUpperCase();
    return !s.includes("CANCEL") && !s.includes("COMPLET");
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

async function loadPatientDashboard() {
    await renderBookingForm();
    await loadAppointments(0);
}

async function renderBookingForm() {
    const container = document.getElementById("booking-container");
    container.innerHTML = `<p class="muted">Loading services...</p>`;

    try {
        const services = await apiRequest("/api/services");

        if (!Array.isArray(services) || services.length === 0) {
            container.innerHTML = `
                <p class="muted">No active clinic services available right now. Ask an ADMIN to add a service first.</p>
            `;
            return;
        }

        const serviceOptions = services.map(s => `
            <option value="${escapeHtml(s.id)}">
                ${escapeHtml(s.name)} (${escapeHtml(s.durationMinutes)} min &middot; &#8377;${escapeHtml(s.price)})
            </option>
        `).join("");

        container.innerHTML = `
            <form id="book-appointment-form">
                <div class="form-grid">
                    <div>
                        <label for="book-service-id">Clinic Service</label>
                        <select id="book-service-id" required>
                            ${serviceOptions}
                        </select>
                    </div>
                    <div>
                        <label for="book-staff-id">Staff ID</label>
                        <div class="inline-row">
                            <input type="number" id="book-staff-id" min="1" placeholder="e.g. 2" required />
                            <button type="button" id="check-availability-btn" class="btn-secondary">Check Slots</button>
                        </div>
                        <small class="hint">Enter the Staff ID created by Admin.</small>
                    </div>
                </div>

                <div id="availability-preview"></div>

                <div class="form-grid">
                    <div>
                        <label for="book-date">Appointment Date</label>
                        <input type="date" id="book-date" required />
                    </div>
                    <div>
                        <label for="book-time">Start Time</label>
                        <input type="time" id="book-time" required />
                    </div>
                </div>

                <button type="submit" class="btn-primary">Book Appointment</button>
            </form>
        `;

        document.getElementById("check-availability-btn").addEventListener("click", async () => {
            const staffId = document.getElementById("book-staff-id").value.trim();
            const preview = document.getElementById("availability-preview");
            if (!staffId) {
                showAlert("Enter a Staff ID to check availability.", "error");
                return;
            }

            preview.innerHTML = `<p class="muted">Checking availability...</p>`;
            try {
                const slots = await apiRequest(`/api/staff/${encodeURIComponent(staffId)}/availability`);
                renderSlotChips(preview, slots);
            } catch (err) {
                preview.innerHTML = "";
                showAlert(err.message, "error");
            }
        });

        document.getElementById("book-appointment-form").addEventListener("submit", async (e) => {
            e.preventDefault();
            clearAlert();
            const btn = e.target.querySelector("button[type='submit']");
            btn.disabled = true;

            try {
                const payload = {
                    staffId: Number(document.getElementById("book-staff-id").value),
                    serviceId: Number(document.getElementById("book-service-id").value),
                    appointmentDate: document.getElementById("book-date").value,
                    startTime: toApiTime(document.getElementById("book-time").value)
                };

                const created = await apiRequest("/api/appointments", {
                    method: "POST",
                    body: JSON.stringify(payload)
                });

                showAlert(
                    `Appointment #${created.id} booked for ${created.appointmentDate} at ${formatTime(created.startTime)}.`,
                    "success"
                );
                document.getElementById("book-date").value = "";
                document.getElementById("book-time").value = "";
                await loadAppointments(0);
            } catch (err) {
                showAlert(err.message, "error");
            } finally {
                btn.disabled = false;
            }
        });
    } catch (err) {
        container.innerHTML = `<p class="muted">Failed to load services.</p>`;
        showAlert(err.message, "error");
    }
}

async function loadAppointments(page = 0) {
    currentAppointmentsPage = Math.max(0, page);
    const listEl = document.getElementById("appointments-list");
    listEl.innerHTML = `<p class="muted">Loading appointments...</p>`;

    try {
        const data = await apiRequest(
            `/api/appointments/my?page=${currentAppointmentsPage}&size=${APPOINTMENTS_PAGE_SIZE}&sort=appointmentDate,desc`
        );
        const { content, number, totalPages, totalElements } = getPageMeta(data);

        if (content.length === 0) {
            listEl.innerHTML = `<p class="muted">No appointments found.</p>`;
            return;
        }

        const rows = content.map(a => {
            const modifiable = canModifyAppointment(a.status);
            return `
                <tr>
                    <td>${escapeHtml(a.serviceName)}</td>
                    <td>${escapeHtml(a.staffName)} <small class="muted">(#${escapeHtml(a.staffId)})</small></td>
                    <td>${escapeHtml(a.appointmentDate)}</td>
                    <td>${escapeHtml(formatTime(a.startTime))} - ${escapeHtml(formatTime(a.endTime))}</td>
                    <td><span class="${getStatusBadgeClass(a.status)}">${escapeHtml(a.status)}</span></td>
                    <td>
                        ${modifiable ? `
                            <div class="action-group">
                                <button type="button" class="btn-secondary btn-sm reschedule-toggle-btn" data-id="${escapeHtml(a.id)}">Reschedule</button>
                                <button type="button" class="btn-danger btn-sm cancel-btn" data-id="${escapeHtml(a.id)}">Cancel</button>
                            </div>
                        ` : `<span class="muted">&mdash;</span>`}
                    </td>
                </tr>
                ${modifiable ? `
                    <tr id="reschedule-row-${escapeHtml(a.id)}" class="hidden">
                        <td colspan="6">
                            <form class="reschedule-form reschedule-box" data-id="${escapeHtml(a.id)}">
                                <input type="date" name="appointmentDate" value="${escapeHtml(a.appointmentDate)}" required />
                                <input type="time" name="startTime" value="${escapeHtml(formatTime(a.startTime))}" required />
                                <button type="submit" class="btn-primary btn-sm">Save</button>
                                <button type="button" class="btn-secondary btn-sm reschedule-close-btn" data-id="${escapeHtml(a.id)}">Close</button>
                            </form>
                        </td>
                    </tr>
                ` : ""}
            `;
        }).join("");

        listEl.innerHTML = `
            <div class="table-wrap">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>Service</th>
                            <th>Staff</th>
                            <th>Date</th>
                            <th>Time</th>
                            <th>Status</th>
                            <th>Actions</th>
                        </tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>
            <div class="pagination">
                <button type="button" id="prev-page-btn" class="btn-secondary btn-sm" ${number <= 0 ? "disabled" : ""}>Previous</button>
                <span class="muted">Page ${number + 1} of ${Math.max(1, totalPages)} (${totalElements} total)</span>
                <button type="button" id="next-page-btn" class="btn-secondary btn-sm" ${number + 1 >= totalPages ? "disabled" : ""}>Next</button>
            </div>
        `;

        document.getElementById("prev-page-btn").addEventListener("click", () => {
            loadAppointments(number - 1);
        });
        document.getElementById("next-page-btn").addEventListener("click", () => {
            loadAppointments(number + 1);
        });

        listEl.querySelectorAll(".reschedule-toggle-btn").forEach(btn => {
            btn.addEventListener("click", () => {
                document.getElementById(`reschedule-row-${btn.dataset.id}`).classList.toggle("hidden");
            });
        });

        listEl.querySelectorAll(".reschedule-close-btn").forEach(btn => {
            btn.addEventListener("click", () => {
                document.getElementById(`reschedule-row-${btn.dataset.id}`).classList.add("hidden");
            });
        });

        listEl.querySelectorAll(".reschedule-form").forEach(form => {
            form.addEventListener("submit", async (e) => {
                e.preventDefault();
                clearAlert();
                const id = form.dataset.id;
                const saveBtn = form.querySelector("button[type='submit']");
                saveBtn.disabled = true;

                try {
                    const appointmentDate = form.elements.appointmentDate.value;
                    const startTime = toApiTime(form.elements.startTime.value);
                    const updated = await apiRequest(`/api/appointments/${encodeURIComponent(id)}/reschedule`, {
                        method: "PATCH",
                        body: JSON.stringify({ appointmentDate, startTime })
                    });
                    showAlert(
                        `Appointment #${updated.id} rescheduled to ${updated.appointmentDate} at ${formatTime(updated.startTime)}.`,
                        "success"
                    );
                    await loadAppointments(currentAppointmentsPage);
                } catch (err) {
                    showAlert(err.message, "error");
                } finally {
                    saveBtn.disabled = false;
                }
            });
        });

        listEl.querySelectorAll(".cancel-btn").forEach(btn => {
            btn.addEventListener("click", async () => {
                const id = btn.dataset.id;
                if (!confirm(`Cancel appointment #${id}?`)) return;
                clearAlert();
                btn.disabled = true;

                try {
                    await apiRequest(`/api/appointments/${encodeURIComponent(id)}/cancel`, {
                        method: "PATCH"
                    });
                    showAlert(`Appointment #${id} cancelled.`, "success");
                    await loadAppointments(currentAppointmentsPage);
                } catch (err) {
                    showAlert(err.message, "error");
                    btn.disabled = false;
                }
            });
        });
    } catch (err) {
        listEl.innerHTML = `<p class="muted">Failed to load appointments.</p>`;
        showAlert(err.message, "error");
    }
}

window.loadPatientDashboard = loadPatientDashboard;