const DAYS_OF_WEEK = [
    "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"
];

async function loadAdminDashboard() {
    const container = document.getElementById("admin-container");

    container.innerHTML = `
        <div class="section-block">
            <h3>1. Create Staff Account</h3>
            <form id="create-staff-form">
                <div class="form-grid">
                    <div>
                        <label for="staff-name">Full Name</label>
                        <input type="text" id="staff-name" maxlength="100" required />
                    </div>
                    <div>
                        <label for="staff-email">Email</label>
                        <input type="email" id="staff-email" maxlength="150" required />
                    </div>
                </div>
                <div>
                    <label for="staff-password">Temporary Password (min 12 characters)</label>
                    <input type="password" id="staff-password" minlength="12" maxlength="72" required />
                </div>
                <button type="submit" class="btn-primary">Create Staff</button>
            </form>
            <div id="created-staff-info" class="hint"></div>
        </div>

        <hr class="section-divider" />

        <div class="section-block">
            <h3>2. Add Staff Availability</h3>
            <form id="create-availability-form">
                <div class="form-grid">
                    <div>
                        <label for="avail-staff-id">Staff ID</label>
                        <div class="inline-row">
                            <input type="number" id="avail-staff-id" min="1" placeholder="Staff ID" required />
                            <button type="button" id="admin-view-slots-btn" class="btn-secondary">View Slots</button>
                        </div>
                    </div>
                    <div>
                        <label for="avail-day">Day of Week</label>
                        <select id="avail-day" required>
                            ${DAYS_OF_WEEK.map(day => `<option value="${day}">${day}</option>`).join("")}
                        </select>
                    </div>
                </div>
                <div class="form-grid">
                    <div>
                        <label for="avail-start">Start Time</label>
                        <input type="time" id="avail-start" required />
                    </div>
                    <div>
                        <label for="avail-end">End Time</label>
                        <input type="time" id="avail-end" required />
                    </div>
                </div>
                <button type="submit" class="btn-primary">Add Availability</button>
            </form>
            <div id="admin-slots-list"></div>
        </div>

        <hr class="section-divider" />

        <div class="section-block">
            <h3>3. Manage Clinic Services</h3>
            <form id="create-service-form">
                <div class="form-grid">
                    <div>
                        <label for="service-name">Service Name</label>
                        <input type="text" id="service-name" maxlength="100" required />
                    </div>
                    <div>
                        <label for="service-duration">Duration (minutes, min 5)</label>
                        <input type="number" id="service-duration" min="5" value="30" required />
                    </div>
                </div>
                <div class="form-grid">
                    <div>
                        <label for="service-price">Price (&#8377;)</label>
                        <input type="number" id="service-price" min="0" step="0.01" value="500" required />
                    </div>
                    <div>
                        <label for="service-desc">Description (optional)</label>
                        <input type="text" id="service-desc" maxlength="500" />
                    </div>
                </div>
                <button type="submit" class="btn-primary">Add Service</button>
            </form>
            <div id="admin-services-list"></div>
        </div>
    `;

    document.getElementById("create-staff-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        clearAlert();
        const btn = e.target.querySelector("button[type='submit']");
        btn.disabled = true;

        try {
            const payload = {
                fullName: document.getElementById("staff-name").value.trim(),
                email: document.getElementById("staff-email").value.trim(),
                password: document.getElementById("staff-password").value
            };

            const user = await apiRequest("/api/auth/staff", {
                method: "POST",
                body: JSON.stringify(payload)
            });

            e.target.reset();
            document.getElementById("avail-staff-id").value = user.id;
            document.getElementById("created-staff-info").innerHTML =
                `Created: <strong>${escapeHtml(user.fullName)}</strong> &mdash; Staff ID: <strong>${escapeHtml(user.id)}</strong> (auto-filled below).`;
            showAlert(`Staff account created with ID ${user.id}.`, "success");
        } catch (err) {
            showAlert(err.message, "error");
        } finally {
            btn.disabled = false;
        }
    });

    document.getElementById("admin-view-slots-btn").addEventListener("click", () => {
        const staffId = document.getElementById("avail-staff-id").value.trim();
        if (!staffId) {
            showAlert("Enter a Staff ID to view slots.", "error");
            return;
        }
        loadAdminStaffSlots(staffId);
    });

    document.getElementById("create-availability-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        clearAlert();
        const btn = e.target.querySelector("button[type='submit']");
        btn.disabled = true;

        try {
            const staffId = Number(document.getElementById("avail-staff-id").value);
            const payload = {
                staffId,
                dayOfWeek: document.getElementById("avail-day").value,
                startTime: toApiTime(document.getElementById("avail-start").value),
                endTime: toApiTime(document.getElementById("avail-end").value)
            };

            await apiRequest("/api/staff/availability", {
                method: "POST",
                body: JSON.stringify(payload)
            });

            showAlert(`Availability added for Staff ID ${staffId} (${payload.dayOfWeek}).`, "success");
            await loadAdminStaffSlots(staffId);
        } catch (err) {
            showAlert(err.message, "error");
        } finally {
            btn.disabled = false;
        }
    });

    document.getElementById("create-service-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        clearAlert();
        const btn = e.target.querySelector("button[type='submit']");
        btn.disabled = true;

        try {
            const desc = document.getElementById("service-desc").value.trim();
            const payload = {
                name: document.getElementById("service-name").value.trim(),
                description: desc || null,
                durationMinutes: Number(document.getElementById("service-duration").value),
                price: Number(document.getElementById("service-price").value)
            };

            const created = await apiRequest("/api/services", {
                method: "POST",
                body: JSON.stringify(payload)
            });

            e.target.reset();
            showAlert(`Service "${created.name}" created (ID ${created.id}).`, "success");
            await loadAdminServices();
        } catch (err) {
            showAlert(err.message, "error");
        } finally {
            btn.disabled = false;
        }
    });

    await loadAdminServices();
}

async function loadAdminStaffSlots(staffId) {
    const slotsEl = document.getElementById("admin-slots-list");
    slotsEl.innerHTML = `<p class="muted">Loading slots...</p>`;
    try {
        const slots = await apiRequest(`/api/staff/${encodeURIComponent(staffId)}/availability`);
        renderSlotChips(slotsEl, slots);
    } catch (err) {
        slotsEl.innerHTML = "";
        showAlert(err.message, "error");
    }
}

async function loadAdminServices() {
    const listEl = document.getElementById("admin-services-list");
    listEl.innerHTML = `<p class="muted">Loading active services...</p>`;

    try {
        const services = await apiRequest("/api/services");
        if (!Array.isArray(services) || services.length === 0) {
            listEl.innerHTML = `<p class="muted">No active services yet.</p>`;
            return;
        }

        listEl.innerHTML = `
            <div class="table-wrap">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>ID</th>
                            <th>Name</th>
                            <th>Duration</th>
                            <th>Price</th>
                            <th>Action</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${services.map(s => `
                            <tr>
                                <td>${escapeHtml(s.id)}</td>
                                <td>
                                    <strong>${escapeHtml(s.name)}</strong>
                                    ${s.description ? `<br/><small class="muted">${escapeHtml(s.description)}</small>` : ""}
                                </td>
                                <td>${escapeHtml(s.durationMinutes)} min</td>
                                <td>&#8377;${escapeHtml(s.price)}</td>
                                <td>
                                    <button type="button" class="btn-danger btn-sm deactivate-service-btn" data-id="${escapeHtml(s.id)}">Deactivate</button>
                                </td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        `;

        listEl.querySelectorAll(".deactivate-service-btn").forEach(btn => {
            btn.addEventListener("click", async () => {
                const id = btn.dataset.id;
                if (!confirm(`Deactivate service #${id}?`)) return;
                clearAlert();
                btn.disabled = true;

                try {
                    await apiRequest(`/api/services/${encodeURIComponent(id)}/deactivate`, {
                        method: "PATCH"
                    });
                    showAlert(`Service #${id} deactivated.`, "success");
                    await loadAdminServices();
                } catch (err) {
                    showAlert(err.message, "error");
                    btn.disabled = false;
                }
            });
        });
    } catch (err) {
        listEl.innerHTML = `<p class="muted">Failed to load services.</p>`;
        showAlert(err.message, "error");
    }
}

window.loadAdminDashboard = loadAdminDashboard;