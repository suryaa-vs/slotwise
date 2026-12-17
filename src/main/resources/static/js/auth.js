function parseJwt(token) {
    try {
        const base64Url = token.split(".")[1];
        if (!base64Url) return null;
        const base64 = base64Url.replace(/-/g, "+").replace(/_/g, "/");
        const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), "=");
        const json = atob(padded);
        return JSON.parse(json);
    } catch {
        return null;
    }
}

function getCurrentUser() {
    const token = getToken();
    if (!token) return null;

    const payload = parseJwt(token);
    if (!payload) return null;

    if (payload.exp && payload.exp * 1000 <= Date.now()) {
        localStorage.removeItem("slotwise_token");
        return null;
    }

    const rawRole = payload.role || "";
    const role = rawRole.replace(/^ROLE_/, "");

    return {
        email: payload.sub || "",
        role
    };
}

function showLoginTab() {
    clearAlert();
    document.getElementById("login-form").classList.remove("hidden");
    document.getElementById("register-form").classList.add("hidden");
    document.getElementById("show-login-tab").classList.add("active");
    document.getElementById("show-register-tab").classList.remove("active");
}

function showRegisterTab() {
    clearAlert();
    document.getElementById("register-form").classList.remove("hidden");
    document.getElementById("login-form").classList.add("hidden");
    document.getElementById("show-register-tab").classList.add("active");
    document.getElementById("show-login-tab").classList.remove("active");
}

function renderAppState() {
    const user = getCurrentUser();
    const authSection = document.getElementById("auth-section");
    const patientSection = document.getElementById("patient-section");
    const staffSection = document.getElementById("staff-section");
    const adminSection = document.getElementById("admin-section");
    const userBar = document.getElementById("user-bar");
    const roleBadge = document.getElementById("user-role-badge");

    if (!user) {
        authSection.classList.remove("hidden");
        patientSection.classList.add("hidden");
        staffSection.classList.add("hidden");
        adminSection.classList.add("hidden");
        userBar.classList.add("hidden");
        roleBadge.textContent = "";
        return;
    }

    authSection.classList.add("hidden");
    userBar.classList.remove("hidden");
    roleBadge.textContent = `${user.email} (${user.role || "USER"})`;

    if (user.role === "ADMIN") {
        adminSection.classList.remove("hidden");
        staffSection.classList.add("hidden");
        patientSection.classList.add("hidden");
        window.loadAdminDashboard?.();
    } else if (user.role === "PATIENT") {
        patientSection.classList.remove("hidden");
        staffSection.classList.add("hidden");
        adminSection.classList.add("hidden");
        window.loadPatientDashboard?.();
    } else if (user.role === "STAFF") {
        staffSection.classList.remove("hidden");
        patientSection.classList.add("hidden");
        adminSection.classList.add("hidden");
        window.loadStaffDashboard?.();
    } else {
        patientSection.classList.add("hidden");
        staffSection.classList.add("hidden");
        adminSection.classList.add("hidden");
        showAlert(`Signed in as ${user.role || "USER"}. No dashboard configured for this role yet.`, "success");
    }
}

function logout() {
    localStorage.removeItem("slotwise_token");
    document.getElementById("login-form").reset();
    document.getElementById("register-form").reset();
    clearAlert();
    showLoginTab();
    renderAppState();
}

document.addEventListener("DOMContentLoaded", () => {
    document.getElementById("show-login-tab").addEventListener("click", showLoginTab);
    document.getElementById("show-register-tab").addEventListener("click", showRegisterTab);
    document.getElementById("logout-btn").addEventListener("click", logout);

    document.getElementById("register-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        clearAlert();
        const btn = e.target.querySelector("button[type='submit']");
        btn.disabled = true;

        try {
            const fullName = document.getElementById("reg-name").value.trim();
            const email = document.getElementById("reg-email").value.trim();
            const password = document.getElementById("reg-password").value;

            const user = await apiRequest("/api/auth/register", {
                method: "POST",
                body: JSON.stringify({ fullName, email, password })
            });

            e.target.reset();
            showLoginTab();
            document.getElementById("login-email").value = user.email || email;
            showAlert(`Account created for ${user.fullName || email}. Please log in.`, "success");
        } catch (err) {
            showAlert(err.message, "error");
        } finally {
            btn.disabled = false;
        }
    });

    document.getElementById("login-form").addEventListener("submit", async (e) => {
        e.preventDefault();
        clearAlert();
        const btn = e.target.querySelector("button[type='submit']");
        btn.disabled = true;

        try {
            const email = document.getElementById("login-email").value.trim();
            const password = document.getElementById("login-password").value;

            const data = await apiRequest("/api/auth/login", {
                method: "POST",
                body: JSON.stringify({ email, password })
            });

            if (!data.token) {
                throw new Error("Login succeeded but no token was returned.");
            }

            localStorage.setItem("slotwise_token", data.token);
            e.target.reset();
            renderAppState();
        } catch (err) {
            showAlert(err.message, "error");
        } finally {
            btn.disabled = false;
        }
    });

    renderAppState();
});