let currentAppointmentsPage = 0;
const APPOINTMENTS_PAGE_SIZE = 5;
let activeDemoOrder = null;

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

function formatPaiseToInr(paise) {
    return (Number(paise ?? 0) / 100).toFixed(2);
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
    if (s.includes("NO_SHOW")) return "status-badge badge-noshow";
    if (s.includes("COMPLET")) return "status-badge badge-completed";
    if (s.includes("CONFIRM")) return "status-badge badge-confirmed";
    return "status-badge badge-active";
}

function canModifyAppointment(status) {
    const s = String(status ?? "").toUpperCase();
    return !s.includes("CANCEL") && !s.includes("COMPLET") && !s.includes("NO_SHOW");
}

function renderPaymentBadge(payment, appointmentStatus) {
    const apptStatus = String(appointmentStatus ?? "").toUpperCase();
    if (payment && payment.status === "PAID") {
        const methodText = payment.paymentMethod ? ` &middot; ${escapeHtml(payment.paymentMethod)}` : "";
        return `<span class="status-badge badge-completed">PAID &#8377;${escapeHtml(formatPaiseToInr(payment.amountPaise))}${methodText}</span>`;
    }
    if (payment && payment.status === "FAILED") {
        return `<span class="status-badge badge-cancelled">FAILED</span>`;
    }
    if (payment && payment.status === "PENDING") {
        return `<span class="status-badge badge-noshow">PENDING</span>`;
    }
    if (apptStatus === "CANCELLED" || apptStatus === "COMPLETED" || apptStatus === "NO_SHOW") {
        return `<span class="muted">&mdash;</span>`;
    }
    return `<span class="muted">Unpaid</span>`;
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

function closeDemoPaymentModal() {
    const modal = document.getElementById("demo-payment-modal");
    if (modal) modal.classList.add("hidden");
    activeDemoOrder = null;
}

function setDemoModalBusy(busy) {
    ["demo-pay-success-btn", "demo-pay-fail-btn", "demo-pay-later-btn", "demo-pay-close-btn"]
        .forEach(id => {
            const el = document.getElementById(id);
            if (el) el.disabled = busy;
        });
}

function bindDemoPaymentModal() {
    const modal = document.getElementById("demo-payment-modal");
    if (!modal || modal.dataset.bound) return;
    modal.dataset.bound = "true";

    const handlePayLater = () => {
        const order = activeDemoOrder;
        closeDemoPaymentModal();
        if (order) {
            showAlert(
                `Payment paused for Appointment #${order.appointmentId}. You can finish anytime using Complete Pay.`,
                "success"
            );
            loadAppointments(currentAppointmentsPage);
        }
    };

    document.getElementById("demo-pay-close-btn").addEventListener("click", handlePayLater);
    document.getElementById("demo-pay-later-btn").addEventListener("click", handlePayLater);

    modal.addEventListener("click", (e) => {
        if (e.target === modal) handlePayLater();
    });

    document.addEventListener("keydown", (e) => {
        if (e.key === "Escape" && !modal.classList.contains("hidden")) {
            handlePayLater();
        }
    });

    const submitOutcome = async (outcome) => {
        if (!activeDemoOrder) return;
        const order = activeDemoOrder;
        const selectedMethod = document.querySelector("input[name='demo-payment-method']:checked")?.value || "UPI";

        clearAlert();
        setDemoModalBusy(true);

        try {
            const result = await apiRequest(
                `/api/payments/orders/${encodeURIComponent(order.orderRef)}/complete`,
                {
                    method: "POST",
                    body: JSON.stringify({
                        method: selectedMethod,
                        outcome,
                        failureReason: outcome === "FAILURE"
                            ? "Simulated bank decline (Demo)"
                            : null
                    })
                }
            );

            closeDemoPaymentModal();
            if (result.status === "PAID") {
                showAlert(
                    `Demo payment verified (${result.paymentMethod}, ${result.transactionRef}). Appointment #${result.appointmentId} is now ${result.appointmentStatus}.`,
                    "success"
                );
            } else {
                showAlert(
                    `Demo payment marked FAILED (${result.failureReason || "Declined"}). Click Retry Pay to try again.`,
                    "error"
                );
            }
            await loadAppointments(currentAppointmentsPage);
        } catch (err) {
            closeDemoPaymentModal();
            showAlert(err.message, "error");
            await loadAppointments(currentAppointmentsPage);
        } finally {
            setDemoModalBusy(false);
        }
    };

    document.getElementById("demo-pay-success-btn").addEventListener("click", () => submitOutcome("SUCCESS"));
    document.getElementById("demo-pay-fail-btn").addEventListener("click", () => submitOutcome("FAILURE"));
}

async function openDemoPaymentModal(appointmentId, triggerBtn = null, { afterBooking = false } = {}) {
    bindDemoPaymentModal();
    if (triggerBtn) triggerBtn.disabled = true;

    try {
        const order = await apiRequest("/api/payments/orders", {
            method: "POST",
            body: JSON.stringify({ appointmentId: Number(appointmentId) })
        });

        activeDemoOrder = order;
        const summary = document.getElementById("demo-pay-summary");
        summary.innerHTML = `
            <div class="demo-summary-row"><span>Service</span><strong>${escapeHtml(order.serviceName)}</strong></div>
            <div class="demo-summary-row"><span>Appointment</span><strong>#${escapeHtml(order.appointmentId)}</strong></div>
            <div class="demo-summary-row"><span>Order Ref</span><code>${escapeHtml(order.orderRef)}</code></div>
            <div class="demo-summary-row demo-summary-total"><span>Amount Due</span><strong>&#8377;${escapeHtml(formatPaiseToInr(order.amountPaise))}</strong></div>
        `;

        setDemoModalBusy(false);
        document.getElementById("demo-payment-modal").classList.remove("hidden");
    } catch (err) {
        if (afterBooking) {
            showAlert(
                `Appointment #${appointmentId} booked! Couldn't open checkout right now (${err.message}). Use Pay Now to retry.`,
                "success"
            );
        } else {
            showAlert(err.message, "error");
        }
    } finally {
        if (triggerBtn) triggerBtn.disabled = false;
    }
}

async function loadPatientDashboard() {
    bindDemoPaymentModal();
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

                <button type="submit" class="btn-primary">Book &amp; Pay (Demo)</button>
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

                document.getElementById("book-date").value = "";
                document.getElementById("book-time").value = "";
                await loadAppointments(0);
                await openDemoPaymentModal(created.id, null, { afterBooking: true });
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
        const [data, payments] = await Promise.all([
            apiRequest(
                `/api/appointments/my?page=${currentAppointmentsPage}&size=${APPOINTMENTS_PAGE_SIZE}&sort=appointmentDate,desc`
            ),
            apiRequest("/api/payments/my").catch(() => [])
        ]);

        const paymentMap = new Map();
        if (Array.isArray(payments)) {
            for (const p of payments) {
                const existing = paymentMap.get(p.appointmentId);
                if (!existing || (p.status === "PAID" && existing.status !== "PAID")) {
                    paymentMap.set(p.appointmentId, p);
                }
            }
        }

        const { content, number, totalPages, totalElements } = getPageMeta(data);

        if (content.length === 0) {
            listEl.innerHTML = `<p class="muted">No appointments found.</p>`;
            return;
        }

        const rows = content.map(a => {
            const modifiable = canModifyAppointment(a.status);
            const payment = paymentMap.get(a.id);
            const needsPayment = String(a.status ?? "").toUpperCase() === "BOOKED"
                && (!payment || payment.status !== "PAID");
            const payLabel = payment?.status === "FAILED"
                ? "Retry Pay"
                : payment?.status === "PENDING"
                    ? "Complete Pay"
                    : "Pay Now";

            return `
                <tr>
                    <td>${escapeHtml(a.serviceName)}</td>
                    <td>${escapeHtml(a.staffName)} <small class="muted">(#${escapeHtml(a.staffId)})</small></td>
                    <td>${escapeHtml(a.appointmentDate)}</td>
                    <td>${escapeHtml(formatTime(a.startTime))} - ${escapeHtml(formatTime(a.endTime))}</td>
                    <td><span class="${getStatusBadgeClass(a.status)}">${escapeHtml(a.status)}</span></td>
                    <td>${renderPaymentBadge(payment, a.status)}</td>
                    <td>
                        ${modifiable ? `
                            <div class="action-group">
                                ${needsPayment ? `
                                    <button type="button" class="btn-primary btn-sm pay-btn" data-id="${escapeHtml(a.id)}">${payLabel}</button>
                                ` : ""}
                                <button type="button" class="btn-secondary btn-sm reschedule-toggle-btn" data-id="${escapeHtml(a.id)}">Reschedule</button>
                                <button type="button" class="btn-danger btn-sm cancel-btn" data-id="${escapeHtml(a.id)}">Cancel</button>
                            </div>
                        ` : `<span class="muted">&mdash;</span>`}
                    </td>
                </tr>
                ${modifiable ? `
                    <tr id="reschedule-row-${escapeHtml(a.id)}" class="hidden">
                        <td colspan="7">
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
                            <th>Payment</th>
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

        listEl.querySelectorAll(".pay-btn").forEach(btn => {
            btn.addEventListener("click", () => {
                clearAlert();
                openDemoPaymentModal(btn.dataset.id, btn);
            });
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