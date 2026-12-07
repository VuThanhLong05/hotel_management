// =============================================================================
// V (VIEW SCRIPT): XỬ LÝ ĐĂNG NHẬP, GIAO DIỆN 5 TAB VÀ GỌI REST API MVC
// =============================================================================

const TOKEN_STORAGE_KEY = "hotel_auth_token";

const state = {
    token: localStorage.getItem(TOKEN_STORAGE_KEY) || "",
    currentUser: null,
    roomTypes: [],
    rooms: [],
    customers: [],
    bookings: [],
    services: [],
    payments: [],
    roomFilter: "all",
    bookingFilter: "all"
};

const ROOM_STATUS_INFO = {
    available:   { label: "Trống",    badge: "bg-success",           cardClass: "room-status-available" },
    occupied:    { label: "Đang ở",   badge: "bg-danger",            cardClass: "room-status-occupied" },
    cleaning:    { label: "Đang dọn", badge: "bg-warning text-dark", cardClass: "room-status-cleaning" },
    maintenance: { label: "Bảo trì",  badge: "bg-secondary",         cardClass: "room-status-maintenance" }
};

const BOOKING_STATUS_INFO = {
    pending:     { label: "Chờ duyệt",      badge: "bg-secondary" },
    confirmed:   { label: "Chờ nhận phòng", badge: "bg-info text-dark" },
    checked_in:  { label: "Đang ở",         badge: "bg-danger" },
    checked_out: { label: "Đã trả phòng",   badge: "bg-success" },
    cancelled:   { label: "Đã hủy",         badge: "bg-dark" }
};

const PAYMENT_METHOD_LABEL = {
    cash: "Tiền mặt",
    bank_transfer: "Chuyển khoản",
    card: "Thẻ NH",
    momo: "Ví MoMo"
};

// =============================================================================
// 1. KHỞI TẠO & KIỂM TRA ĐĂNG NHẬP KHI MỞ TRANG
// =============================================================================
document.addEventListener("DOMContentLoaded", () => {
    initDefaultDates();
    bindEvents();
    checkExistingSession();
});

function initDefaultDates() {
    const today = new Date();
    const tomorrow = new Date(today);
    tomorrow.setDate(today.getDate() + 1);
    document.getElementById("booking-checkin-date").value = toDateInputValue(today);
    document.getElementById("booking-checkout-date").value = toDateInputValue(tomorrow);
}

function bindEvents() {
    // Đăng nhập & Đăng xuất
    document.getElementById("login-form").addEventListener("submit", handleLogin);
    document.getElementById("btn-logout").addEventListener("click", handleLogout);

    // Làm mới dữ liệu
    document.getElementById("btn-refresh-all").addEventListener("click", () => {
        loadAllData();
        showToast("Đã làm mới dữ liệu từ MySQL!", "success");
    });

    // Tab 1: Lọc phòng
    document.getElementById("room-filter-group").addEventListener("click", (e) => {
        const btn = e.target.closest("button[data-room-filter]");
        if (!btn) return;
        state.roomFilter = btn.dataset.roomFilter;
        document.querySelectorAll("#room-filter-group button").forEach(b => b.classList.remove("active"));
        btn.classList.add("active");
        renderRooms();
    });

    // Tab 2: Khách hàng cũ / mới & Đặt phòng
    document.querySelectorAll('input[name="customerMode"]').forEach(radio => {
        radio.addEventListener("change", () => {
            const isNew = document.getElementById("mode-new").checked;
            document.getElementById("existing-customer-box").classList.toggle("d-none", isNew);
            document.getElementById("new-customer-box").classList.toggle("d-none", !isNew);
        });
    });
    document.getElementById("booking-checkin-date").addEventListener("change", updateBookingEstimate);
    document.getElementById("booking-checkout-date").addEventListener("change", updateBookingEstimate);
    document.getElementById("booking-form").addEventListener("submit", handleCreateBooking);
    document.getElementById("booking-status-filter").addEventListener("change", (e) => {
        state.bookingFilter = e.target.value;
        renderBookings();
    });

    // Tab 3: Dịch vụ & Thanh toán
    document.getElementById("service-booking-select").addEventListener("change", (e) => {
        loadBookingDetail(e.target.value);
    });
    document.getElementById("add-service-form").addEventListener("submit", handleAddService);
    document.getElementById("btn-checkout-pay").addEventListener("click", handleCheckoutFromTab3);

    // Tab 4: Quản lý Loại phòng & Phòng
    document.getElementById("room-type-form").addEventListener("submit", handleSaveRoomType);
    document.getElementById("room-manage-form").addEventListener("submit", handleSaveRoom);

    // Tab 5: Quản lý Dịch vụ
    document.getElementById("service-manage-form").addEventListener("submit", handleSaveService);
}

// =============================================================================
// 2. XỬ LÝ ĐĂNG NHẬP / ĐĂNG XUẤT & GỌI API CHUNG
// =============================================================================
function fillDemoLogin(username, password) {
    document.getElementById("login-username").value = username;
    document.getElementById("login-password").value = password;
}

async function checkExistingSession() {
    if (!state.token) {
        showLoginScreen();
        return;
    }
    try {
        const user = await apiFetch("/api/auth/me");
        state.currentUser = user;
        showDashboardScreen();
        await loadAllData();
    } catch (err) {
        clearAuthSession();
        showLoginScreen();
    }
}

async function handleLogin(e) {
    e.preventDefault();
    const username = document.getElementById("login-username").value.trim();
    const password = document.getElementById("login-password").value;

    try {
        const res = await apiFetch("/api/auth/login", {
            method: "POST",
            body: JSON.stringify({ username, password })
        });

        state.token = res.token;
        state.currentUser = res.user;
        localStorage.setItem(TOKEN_STORAGE_KEY, res.token);

        showToast(`Xin chào ${res.user.full_name}!`, "success");
        showDashboardScreen();
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

async function handleLogout() {
    try {
        if (state.token) {
            await fetch("/api/auth/logout", {
                method: "POST",
                headers: { "Authorization": `Bearer ${state.token}` }
            });
        }
    } catch (ignored) {
    }
    clearAuthSession();
    showLoginScreen();
    showToast("Bạn đã đăng xuất khỏi hệ thống.", "success");
}

function clearAuthSession() {
    state.token = "";
    state.currentUser = null;
    localStorage.removeItem(TOKEN_STORAGE_KEY);
}

function showLoginScreen() {
    document.getElementById("login-screen").classList.remove("d-none");
    document.getElementById("dashboard-screen").classList.add("d-none");
}

function showDashboardScreen() {
    document.getElementById("login-screen").classList.add("d-none");
    document.getElementById("dashboard-screen").classList.remove("d-none");
    const userLabel = state.currentUser
        ? `${state.currentUser.full_name} (${state.currentUser.role})`
        : "---";
    document.getElementById("current-user-label").textContent = userLabel;
}

async function apiFetch(url, options = {}) {
    const headers = {
        "Content-Type": "application/json",
        ...(options.headers || {})
    };
    if (state.token) {
        headers["Authorization"] = `Bearer ${state.token}`;
    }

    const response = await fetch(url, { ...options, headers });
    const data = await response.json();

    if (response.status === 401 && !url.includes("/api/auth/login")) {
        clearAuthSession();
        showLoginScreen();
        throw new Error(data.error || "Phiên đăng nhập đã hết hạn!");
    }
    if (!response.ok) {
        throw new Error(data.error || "Có lỗi xảy ra khi gọi API!");
    }
    return data;
}

async function loadAllData() {
    try {
        const [roomTypes, rooms, customers, bookings, services, payments] = await Promise.all([
            apiFetch("/api/room-types"),
            apiFetch("/api/rooms"),
            apiFetch("/api/customers"),
            apiFetch("/api/bookings"),
            apiFetch("/api/services"),
            apiFetch("/api/payments")
        ]);

        state.roomTypes = roomTypes;
        state.rooms = rooms;
        state.customers = customers;
        state.bookings = bookings;
        state.services = services;
        state.payments = payments;

        renderKpis();
        renderRooms();
        renderCustomerOptions();
        renderAvailableRoomCheckboxes();
        renderBookings();
        renderServiceOptions();
        renderCheckedInBookingOptions();
        renderPayments();

        // Tab 4 & Tab 5
        renderRoomTypesTable();
        renderRoomTypeDropdown();
        renderManageRoomsTable();
        renderManageServicesTable();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

// =============================================================================
// 3. TAB 1 - SƠ ĐỒ PHÒNG & KPI
// =============================================================================
function renderKpis() {
    const total = state.rooms.length;
    const available = state.rooms.filter(r => r.status === "available").length;
    const occupied = state.rooms.filter(r => r.status === "occupied").length;
    const other = total - available - occupied;

    document.getElementById("kpi-total").textContent = total;
    document.getElementById("kpi-available").textContent = available;
    document.getElementById("kpi-occupied").textContent = occupied;
    document.getElementById("kpi-other").textContent = other;
}

function renderRooms() {
    const grid = document.getElementById("rooms-grid");
    const filtered = state.roomFilter === "all"
        ? state.rooms
        : state.rooms.filter(r => r.status === state.roomFilter);

    if (filtered.length === 0) {
        grid.innerHTML = `<div class="col-12 text-center text-muted py-4">Không có phòng nào phù hợp bộ lọc.</div>`;
        return;
    }

    grid.innerHTML = filtered.map(room => {
        const info = ROOM_STATUS_INFO[room.status] || { label: room.status, badge: "bg-secondary", cardClass: "" };
        const guestBadge = room.current_guest_name
            ? `<div class="small text-danger mt-2"><i class="bi bi-person-fill me-1"></i>Khách: <strong>${escapeHtml(room.current_guest_name)}</strong> (${escapeHtml(room.active_booking_code)})</div>`
            : `<div class="small text-muted mt-2"><i class="bi bi-people me-1"></i>Sức chứa: ${room.capacity} khách</div>`;

        return `
            <div class="col-12 col-sm-6 col-md-4 col-xl-3">
                <div class="card room-card ${info.cardClass} h-100">
                    <div class="card-body d-flex flex-column justify-content-between">
                        <div>
                            <div class="d-flex justify-content-between align-items-start mb-1">
                                <h5 class="fw-bold mb-0">Phòng ${escapeHtml(room.room_number)}</h5>
                                <span class="badge ${info.badge}">${info.label}</span>
                            </div>
                            <div class="small text-muted mb-2">Tầng ${room.floor} • ${escapeHtml(room.room_type_name)}</div>
                            <div class="fw-semibold text-primary">${formatMoney(room.base_price)} / đêm</div>
                            ${guestBadge}
                        </div>

                        <div class="mt-3 pt-2 border-top">
                            <label class="form-label small text-muted mb-1">Đổi trạng thái nhanh:</label>
                            <select class="form-select form-select-sm"
                                    onchange="changeRoomStatus(${room.id}, this.value, '${room.status}')">
                                <option value="available"   ${room.status === "available" ? "selected" : ""}>Trống (available)</option>
                                <option value="occupied"    ${room.status === "occupied" ? "selected" : ""}>Đang ở (occupied)</option>
                                <option value="cleaning"    ${room.status === "cleaning" ? "selected" : ""}>Đang dọn (cleaning)</option>
                                <option value="maintenance" ${room.status === "maintenance" ? "selected" : ""}>Bảo trì (maintenance)</option>
                            </select>
                        </div>
                    </div>
                </div>
            </div>
        `;
    }).join("");
}

async function changeRoomStatus(roomId, newStatus, oldStatus) {
    if (newStatus === oldStatus) return;
    try {
        const res = await apiFetch("/api/rooms/status", {
            method: "POST",
            body: JSON.stringify({ roomId, status: newStatus })
        });
        showToast(res.message, "success");
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
        renderRooms();
    }
}

// =============================================================================
// 4. TAB 2 - ĐẶT PHÒNG & CHECK-IN / CHECK-OUT
// =============================================================================
function renderCustomerOptions() {
    const select = document.getElementById("booking-customer-select");
    const currentValue = select.value;
    select.innerHTML = `<option value="">-- Chọn khách hàng --</option>` +
        state.customers.map(c =>
            `<option value="${c.id}">${escapeHtml(c.full_name)} - ${escapeHtml(c.phone)}</option>`
        ).join("");
    if (currentValue) select.value = currentValue;
}

function renderAvailableRoomCheckboxes() {
    const box = document.getElementById("booking-available-rooms");
    const availableRooms = state.rooms.filter(r => r.status === "available");

    if (availableRooms.length === 0) {
        box.innerHTML = `<div class="text-muted small p-2">Hiện không còn phòng trống nào!</div>`;
        updateBookingEstimate();
        return;
    }

    box.innerHTML = availableRooms.map(r => `
        <div class="form-check available-room-item">
            <input class="form-check-input room-checkbox" type="checkbox"
                   value="${r.id}" data-price="${r.base_price}" id="chk-room-${r.id}"
                   onchange="updateBookingEstimate()">
            <label class="form-check-label d-flex justify-content-between w-100 small" for="chk-room-${r.id}">
                <span><strong>Phòng ${escapeHtml(r.room_number)}</strong> - ${escapeHtml(r.room_type_name)} (Tầng ${r.floor})</span>
                <span class="text-primary fw-semibold">${formatMoney(r.base_price)}</span>
            </label>
        </div>
    `).join("");

    updateBookingEstimate();
}

function updateBookingEstimate() {
    const el = document.getElementById("booking-estimate");
    const checkInVal = document.getElementById("booking-checkin-date").value;
    const checkOutVal = document.getElementById("booking-checkout-date").value;
    const checkedBoxes = Array.from(document.querySelectorAll(".room-checkbox:checked"));

    if (!checkInVal || !checkOutVal || checkedBoxes.length === 0) {
        el.textContent = "Chọn phòng và ngày để xem tạm tính tiền phòng.";
        return;
    }

    const d1 = new Date(checkInVal);
    const d2 = new Date(checkOutVal);
    const nights = Math.round((d2 - d1) / (1000 * 60 * 60 * 24));
    if (nights <= 0) {
        el.innerHTML = `<span class="text-danger">Ngày trả phòng phải sau ngày nhận phòng ít nhất 1 đêm!</span>`;
        return;
    }

    const pricePerNight = checkedBoxes.reduce((sum, chk) => sum + Number(chk.dataset.price || 0), 0);
    const total = pricePerNight * nights;
    el.innerHTML = `Tạm tính: <strong>${checkedBoxes.length} phòng</strong> × <strong>${nights} đêm</strong> = <strong class="text-primary">${formatMoney(total)}</strong>`;
}

async function handleCreateBooking(e) {
    e.preventDefault();
    const isNewCustomer = document.getElementById("mode-new").checked;
    const customerId = isNewCustomer ? 0 : Number(document.getElementById("booking-customer-select").value || 0);
    const newCustomerName = document.getElementById("new-customer-name").value.trim();
    const newCustomerPhone = document.getElementById("new-customer-phone").value.trim();
    const newCustomerCccd = document.getElementById("new-customer-cccd").value.trim();
    const checkInDate = document.getElementById("booking-checkin-date").value;
    const checkOutDate = document.getElementById("booking-checkout-date").value;
    const note = document.getElementById("booking-note").value.trim();
    const checkInNow = document.getElementById("booking-checkin-now").checked;
    const roomIds = Array.from(document.querySelectorAll(".room-checkbox:checked")).map(cb => Number(cb.value));

    try {
        const res = await apiFetch("/api/bookings", {
            method: "POST",
            body: JSON.stringify({
                customerId,
                newCustomerName,
                newCustomerPhone,
                newCustomerCccd,
                checkInDate,
                checkOutDate,
                roomIds,
                note,
                checkInNow
            })
        });

        showToast(`Tạo đơn ${res.bookingCode} thành công!`, "success");
        document.getElementById("new-customer-name").value = "";
        document.getElementById("new-customer-phone").value = "";
        document.getElementById("new-customer-cccd").value = "";
        document.getElementById("booking-note").value = "";
        document.getElementById("booking-checkin-now").checked = false;

        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

function renderBookings() {
    const tbody = document.getElementById("bookings-tbody");
    const filtered = state.bookingFilter === "all"
        ? state.bookings
        : state.bookings.filter(b => b.status === state.bookingFilter);

    if (filtered.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" class="text-center text-muted py-4">Chưa có đơn đặt phòng nào.</td></tr>`;
        return;
    }

    tbody.innerHTML = filtered.map(b => {
        const st = BOOKING_STATUS_INFO[b.status] || { label: b.status, badge: "bg-secondary" };
        let actionsHtml = `<span class="text-muted">-</span>`;

        if (b.status === "confirmed" || b.status === "pending") {
            actionsHtml = `
                <div class="d-flex justify-content-end gap-1">
                    <button class="btn btn-success btn-sm" onclick="checkInBooking(${b.id})">
                        <i class="bi bi-box-arrow-in-right"></i> Check-in
                    </button>
                    <button class="btn btn-outline-danger btn-sm" onclick="cancelBooking(${b.id})">Hủy</button>
                </div>
            `;
        } else if (b.status === "checked_in") {
            actionsHtml = `
                <div class="d-flex justify-content-end gap-1">
                    <button class="btn btn-warning btn-sm fw-semibold" onclick="quickCheckOut(${b.id})">
                        <i class="bi bi-box-arrow-right"></i> Check-out
                    </button>
                    <button class="btn btn-outline-primary btn-sm" onclick="goToServiceTab(${b.id})">
                        Dịch vụ
                    </button>
                </div>
            `;
        }

        return `
            <tr>
                <td class="fw-semibold">${escapeHtml(b.booking_code)}</td>
                <td>
                    <div>${escapeHtml(b.customer_name)}</div>
                    <div class="text-muted" style="font-size: 0.75rem;">${escapeHtml(b.customer_phone)}</div>
                </td>
                <td><span class="badge bg-light text-dark border">P. ${escapeHtml(b.room_numbers || "---")}</span></td>
                <td>
                    <div>${escapeHtml(b.check_in_date)}</div>
                    <div class="text-muted">→ ${escapeHtml(b.check_out_date)}</div>
                </td>
                <td class="text-end fw-semibold text-primary">${formatMoney(b.total_amount)}</td>
                <td><span class="badge ${st.badge}">${st.label}</span></td>
                <td class="text-end">${actionsHtml}</td>
            </tr>
        `;
    }).join("");
}

async function checkInBooking(bookingId) {
    try {
        const res = await apiFetch("/api/bookings/checkin", {
            method: "POST",
            body: JSON.stringify({ bookingId })
        });
        showToast(res.message, "success");
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

async function cancelBooking(bookingId) {
    if (!confirm("Bạn có chắc muốn hủy đơn đặt phòng này?")) return;
    try {
        const res = await apiFetch("/api/bookings/cancel", {
            method: "POST",
            body: JSON.stringify({ bookingId })
        });
        showToast(res.message, "success");
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

async function quickCheckOut(bookingId) {
    const b = state.bookings.find(item => item.id === bookingId);
    const bookingCode = b ? b.booking_code : `#${bookingId}`;
    if (!confirm(`Xác nhận Check-out và thanh toán tiền mặt cho đơn ${bookingCode}?`)) return;
    try {
        const res = await apiFetch("/api/bookings/checkout", {
            method: "POST",
            body: JSON.stringify({ bookingId, paymentMethod: "cash" })
        });
        showToast(`Đã Check-out đơn ${bookingCode}! Tổng thu: ${formatMoney(res.grandTotal)}.`, "success");
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

function goToServiceTab(bookingId) {
    const tabTrigger = bootstrap.Tab.getOrCreateInstance(document.getElementById("tab-btn-services"));
    tabTrigger.show();
    const select = document.getElementById("service-booking-select");
    select.value = String(bookingId);
    loadBookingDetail(bookingId);
}

// =============================================================================
// 5. TAB 3 - DỊCH VỤ & THANH TOÁN
// =============================================================================
function renderServiceOptions() {
    const select = document.getElementById("service-select");
    const current = select.value;
    select.innerHTML = `<option value="">-- Chọn dịch vụ --</option>` +
        state.services.map(s =>
            `<option value="${s.id}">${escapeHtml(s.name)} (${formatMoney(s.price)} / ${escapeHtml(s.unit)})</option>`
        ).join("");
    if (current) select.value = current;
}

function renderCheckedInBookingOptions() {
    const select = document.getElementById("service-booking-select");
    const previousId = select.value;
    const activeBookings = state.bookings.filter(b => b.status === "checked_in");

    select.innerHTML = `<option value="">-- Chọn đơn khách đang ở (${activeBookings.length}) --</option>` +
        activeBookings.map(b =>
            `<option value="${b.id}">${escapeHtml(b.booking_code)} | P. ${escapeHtml(b.room_numbers)} | ${escapeHtml(b.customer_name)}</option>`
        ).join("");

    if (previousId && activeBookings.some(b => String(b.id) === String(previousId))) {
        select.value = previousId;
        loadBookingDetail(previousId);
    } else {
        resetBillSummary();
    }
}

async function loadBookingDetail(bookingId) {
    if (!bookingId) {
        resetBillSummary();
        return;
    }

    try {
        const detail = await apiFetch(`/api/bookings/detail?id=${bookingId}`);
        const roomNames = (detail.rooms || []).map(r => `P.${r.room_number} (${r.room_type_name})`).join(", ");

        document.getElementById("bill-customer-info").textContent = `${detail.customer_name} (${detail.customer_phone})`;
        document.getElementById("bill-rooms-info").textContent = roomNames || "---";
        document.getElementById("bill-nights").textContent = detail.nights;
        document.getElementById("bill-room-total").textContent = formatMoney(detail.roomTotal);
        document.getElementById("bill-service-total").textContent = formatMoney(detail.serviceTotal);
        document.getElementById("bill-grand-total").textContent = formatMoney(detail.grandTotal);
        document.getElementById("btn-checkout-pay").disabled = false;

        const tbody = document.getElementById("booking-services-tbody");
        const usedServices = detail.services || [];
        if (usedServices.length === 0) {
            tbody.innerHTML = `<tr><td colspan="4" class="text-center text-muted py-3">Đơn này chưa gọi dịch vụ nào.</td></tr>`;
        } else {
            tbody.innerHTML = usedServices.map(item => `
                <tr>
                    <td>${escapeHtml(item.service_name)} <span class="text-muted">(${escapeHtml(item.unit)})</span></td>
                    <td class="text-end">${formatMoney(item.unit_price)}</td>
                    <td class="text-center">${item.quantity}</td>
                    <td class="text-end fw-semibold">${formatMoney(item.line_total)}</td>
                </tr>
            `).join("");
        }
    } catch (err) {
        showToast(err.message, "danger");
        resetBillSummary();
    }
}

function resetBillSummary() {
    document.getElementById("bill-customer-info").textContent = "---";
    document.getElementById("bill-rooms-info").textContent = "---";
    document.getElementById("bill-nights").textContent = "0";
    document.getElementById("bill-room-total").textContent = "0 ₫";
    document.getElementById("bill-service-total").textContent = "0 ₫";
    document.getElementById("bill-grand-total").textContent = "0 ₫";
    document.getElementById("btn-checkout-pay").disabled = true;
    document.getElementById("booking-services-tbody").innerHTML = `
        <tr><td colspan="4" class="text-center text-muted py-3">Hãy chọn một đơn đang ở bên trái để xem chi tiết dịch vụ.</td></tr>
    `;
}

async function handleAddService(e) {
    e.preventDefault();
    const bookingId = Number(document.getElementById("service-booking-select").value || 0);
    const serviceId = Number(document.getElementById("service-select").value || 0);
    const quantity = Number(document.getElementById("service-quantity").value || 1);

    if (!bookingId) {
        showToast("Vui lòng chọn đơn đặt phòng đang ở trước khi thêm dịch vụ!", "danger");
        return;
    }

    try {
        const res = await apiFetch("/api/booking-services", {
            method: "POST",
            body: JSON.stringify({ bookingId, serviceId, quantity })
        });
        showToast(res.message, "success");
        document.getElementById("service-quantity").value = "1";
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

async function handleCheckoutFromTab3() {
    const bookingId = Number(document.getElementById("service-booking-select").value || 0);
    const paymentMethod = document.getElementById("payment-method-select").value;
    if (!bookingId) return;

    const grandTotalText = document.getElementById("bill-grand-total").textContent;
    if (!confirm(`Xác nhận thanh toán ${grandTotalText} và trả phòng?`)) return;

    try {
        const res = await apiFetch("/api/bookings/checkout", {
            method: "POST",
            body: JSON.stringify({ bookingId, paymentMethod })
        });
        showToast(`Thanh toán thành công ${formatMoney(res.grandTotal)}! Phòng đã chuyển sang Đang dọn.`, "success");
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

function renderPayments() {
    const tbody = document.getElementById("payments-tbody");
    if (state.payments.length === 0) {
        tbody.innerHTML = `<tr><td colspan="5" class="text-center text-muted py-3">Chưa có giao dịch thanh toán nào.</td></tr>`;
        return;
    }

    tbody.innerHTML = state.payments.map(p => `
        <tr>
            <td class="fw-semibold">${escapeHtml(p.booking_code)}</td>
            <td>${escapeHtml(p.customer_name)}</td>
            <td class="text-end fw-bold text-success">${formatMoney(p.amount)}</td>
            <td><span class="badge bg-light text-dark border">${PAYMENT_METHOD_LABEL[p.payment_method] || escapeHtml(p.payment_method)}</span></td>
            <td class="text-muted">${formatDateTime(p.paid_at)}</td>
        </tr>
    `).join("");
}

// =============================================================================
// 6. TAB 4 - QUẢN LÝ LOẠI PHÒNG & PHÒNG (CRUD)
// =============================================================================
function renderRoomTypeDropdown() {
    const select = document.getElementById("room-manage-type");
    const current = select.value;
    select.innerHTML = `<option value="">-- Chọn loại phòng --</option>` +
        state.roomTypes.map(rt =>
            `<option value="${rt.id}">${escapeHtml(rt.name)} (${formatMoney(rt.base_price)})</option>`
        ).join("");
    if (current) select.value = current;
}

function renderRoomTypesTable() {
    const tbody = document.getElementById("room-types-tbody");
    if (state.roomTypes.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa có loại phòng nào.</td></tr>`;
        return;
    }

    tbody.innerHTML = state.roomTypes.map(rt => `
        <tr>
            <td>#${rt.id}</td>
            <td class="fw-semibold">${escapeHtml(rt.name)}</td>
            <td class="text-end text-primary fw-semibold">${formatMoney(rt.base_price)}</td>
            <td class="text-center">${rt.capacity} người</td>
            <td class="text-muted">${escapeHtml(rt.description || "---")}</td>
            <td class="text-end">
                <div class="d-flex justify-content-end gap-1">
                    <button class="btn btn-outline-primary btn-sm" onclick="editRoomType(${rt.id})">Sửa</button>
                    <button class="btn btn-outline-danger btn-sm" onclick="deleteRoomType(${rt.id})">Xóa</button>
                </div>
            </td>
        </tr>
    `).join("");
}

function editRoomType(id) {
    const rt = state.roomTypes.find(item => item.id === id);
    if (!rt) return;
    document.getElementById("rt-id").value = rt.id;
    document.getElementById("rt-name").value = rt.name || "";
    document.getElementById("rt-price").value = rt.base_price || "";
    document.getElementById("rt-capacity").value = rt.capacity || 2;
    document.getElementById("rt-description").value = rt.description || "";
    document.getElementById("rt-image-url").value = rt.image_url || "";

    document.getElementById("rt-form-title").textContent = `Cập nhật loại phòng #${rt.id}`;
    document.getElementById("rt-submit-btn").innerHTML = `<i class="bi bi-save me-1"></i> Lưu thay đổi`;
    document.getElementById("rt-cancel-btn").classList.remove("d-none");
}

function resetRoomTypeForm() {
    document.getElementById("room-type-form").reset();
    document.getElementById("rt-id").value = "";
    document.getElementById("rt-capacity").value = "2";
    document.getElementById("rt-form-title").textContent = "Thêm loại phòng mới";
    document.getElementById("rt-submit-btn").innerHTML = `<i class="bi bi-plus-lg me-1"></i> Thêm loại phòng`;
    document.getElementById("rt-cancel-btn").classList.add("d-none");
}

async function handleSaveRoomType(e) {
    e.preventDefault();
    const id = Number(document.getElementById("rt-id").value || 0);
    const payload = {
        id,
        name: document.getElementById("rt-name").value.trim(),
        basePrice: Number(document.getElementById("rt-price").value || 0),
        capacity: Number(document.getElementById("rt-capacity").value || 2),
        description: document.getElementById("rt-description").value.trim(),
        imageUrl: document.getElementById("rt-image-url").value.trim()
    };

    try {
        const res = await apiFetch("/api/room-types", {
            method: id > 0 ? "PUT" : "POST",
            body: JSON.stringify(payload)
        });
        showToast(res.message, "success");
        resetRoomTypeForm();
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

async function deleteRoomType(id) {
    const rt = state.roomTypes.find(item => item.id === id);
    const name = rt ? rt.name : `#${id}`;
    if (!confirm(`Bạn có chắc muốn xóa loại phòng "${name}"?`)) return;
    try {
        const res = await apiFetch(`/api/room-types?id=${id}`, { method: "DELETE" });
        showToast(res.message, "success");
        resetRoomTypeForm();
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

function renderManageRoomsTable() {
    const tbody = document.getElementById("manage-rooms-tbody");
    if (state.rooms.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="text-center text-muted py-3">Chưa có phòng nào.</td></tr>`;
        return;
    }

    tbody.innerHTML = state.rooms.map(r => {
        const info = ROOM_STATUS_INFO[r.status] || { label: r.status, badge: "bg-secondary" };
        return `
            <tr>
                <td class="fw-bold">Phòng ${escapeHtml(r.room_number)}</td>
                <td class="text-center">Tầng ${r.floor}</td>
                <td>${escapeHtml(r.room_type_name)}</td>
                <td class="text-end text-primary fw-semibold">${formatMoney(r.base_price)}</td>
                <td><span class="badge ${info.badge}">${info.label}</span></td>
                <td class="text-end">
                    <div class="d-flex justify-content-end gap-1">
                        <button class="btn btn-outline-primary btn-sm" onclick="editRoom(${r.id})">Sửa</button>
                        <button class="btn btn-outline-danger btn-sm" onclick="deleteRoom(${r.id})">Xóa</button>
                    </div>
                </td>
            </tr>
        `;
    }).join("");
}

function editRoom(id) {
    const r = state.rooms.find(item => item.id === id);
    if (!r) return;
    document.getElementById("room-manage-id").value = r.id;
    document.getElementById("room-manage-number").value = r.room_number || "";
    document.getElementById("room-manage-floor").value = r.floor || 1;
    document.getElementById("room-manage-type").value = String(r.room_type_id);
    document.getElementById("room-manage-status").value = r.status || "available";

    document.getElementById("room-form-title").textContent = `Cập nhật Phòng ${r.room_number}`;
    document.getElementById("room-submit-btn").innerHTML = `<i class="bi bi-save me-1"></i> Lưu thay đổi`;
    document.getElementById("room-cancel-btn").classList.remove("d-none");
}

function resetRoomManageForm() {
    document.getElementById("room-manage-form").reset();
    document.getElementById("room-manage-id").value = "";
    document.getElementById("room-manage-floor").value = "1";
    document.getElementById("room-manage-status").value = "available";
    document.getElementById("room-form-title").textContent = "Thêm phòng mới";
    document.getElementById("room-submit-btn").innerHTML = `<i class="bi bi-plus-lg me-1"></i> Thêm phòng`;
    document.getElementById("room-cancel-btn").classList.add("d-none");
}

async function handleSaveRoom(e) {
    e.preventDefault();
    const id = Number(document.getElementById("room-manage-id").value || 0);
    const payload = {
        id,
        roomNumber: document.getElementById("room-manage-number").value.trim(),
        floor: Number(document.getElementById("room-manage-floor").value || 1),
        roomTypeId: Number(document.getElementById("room-manage-type").value || 0),
        status: document.getElementById("room-manage-status").value
    };

    try {
        const res = await apiFetch("/api/rooms", {
            method: id > 0 ? "PUT" : "POST",
            body: JSON.stringify(payload)
        });
        showToast(res.message, "success");
        resetRoomManageForm();
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

async function deleteRoom(id) {
    const r = state.rooms.find(item => item.id === id);
    const roomNumber = r ? r.room_number : `#${id}`;
    if (!confirm(`Bạn có chắc muốn xóa Phòng ${roomNumber}?`)) return;
    try {
        const res = await apiFetch(`/api/rooms?id=${id}`, { method: "DELETE" });
        showToast(res.message, "success");
        resetRoomManageForm();
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

// =============================================================================
// 7. TAB 5 - QUẢN LÝ DỊCH VỤ (CRUD)
// =============================================================================
function renderManageServicesTable() {
    const tbody = document.getElementById("manage-services-tbody");
    if (state.services.length === 0) {
        tbody.innerHTML = `<tr><td colspan="5" class="text-center text-muted py-3">Chưa có dịch vụ nào.</td></tr>`;
        return;
    }

    tbody.innerHTML = state.services.map(s => `
        <tr>
            <td>#${s.id}</td>
            <td class="fw-semibold">${escapeHtml(s.name)}</td>
            <td class="text-end text-primary fw-semibold">${formatMoney(s.price)}</td>
            <td><span class="badge bg-light text-dark border">${escapeHtml(s.unit)}</span></td>
            <td class="text-end">
                <div class="d-flex justify-content-end gap-1">
                    <button class="btn btn-outline-primary btn-sm" onclick="editService(${s.id})">Sửa</button>
                    <button class="btn btn-outline-danger btn-sm" onclick="deleteService(${s.id})">Xóa</button>
                </div>
            </td>
        </tr>
    `).join("");
}

function editService(id) {
    const s = state.services.find(item => item.id === id);
    if (!s) return;
    document.getElementById("srv-id").value = s.id;
    document.getElementById("srv-name").value = s.name || "";
    document.getElementById("srv-price").value = s.price ?? "";
    document.getElementById("srv-unit").value = s.unit || "";

    document.getElementById("srv-form-title").textContent = `Cập nhật dịch vụ #${s.id}`;
    document.getElementById("srv-submit-btn").innerHTML = `<i class="bi bi-save me-1"></i> Lưu thay đổi`;
    document.getElementById("srv-cancel-btn").classList.remove("d-none");
}

function resetServiceManageForm() {
    document.getElementById("service-manage-form").reset();
    document.getElementById("srv-id").value = "";
    document.getElementById("srv-form-title").textContent = "Thêm dịch vụ mới";
    document.getElementById("srv-submit-btn").innerHTML = `<i class="bi bi-plus-lg me-1"></i> Thêm dịch vụ`;
    document.getElementById("srv-cancel-btn").classList.add("d-none");
}

async function handleSaveService(e) {
    e.preventDefault();
    const id = Number(document.getElementById("srv-id").value || 0);
    const payload = {
        id,
        name: document.getElementById("srv-name").value.trim(),
        price: Number(document.getElementById("srv-price").value || 0),
        unit: document.getElementById("srv-unit").value.trim()
    };

    try {
        const res = await apiFetch("/api/services", {
            method: id > 0 ? "PUT" : "POST",
            body: JSON.stringify(payload)
        });
        showToast(res.message, "success");
        resetServiceManageForm();
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

async function deleteService(id) {
    const s = state.services.find(item => item.id === id);
    const name = s ? s.name : `#${id}`;
    if (!confirm(`Bạn có chắc muốn xóa dịch vụ "${name}"?`)) return;
    try {
        const res = await apiFetch(`/api/services?id=${id}`, { method: "DELETE" });
        showToast(res.message, "success");
        resetServiceManageForm();
        await loadAllData();
    } catch (err) {
        showToast(err.message, "danger");
    }
}

// =============================================================================
// 8. CÁC HÀM TIỆN ÍCH ĐỊNH DẠNG DỮ LIỆU & THÔNG BÁO
// =============================================================================
function formatMoney(amount) {
    const num = Number(amount || 0);
    return new Intl.NumberFormat("vi-VN").format(num) + " ₫";
}

function toDateInputValue(date) {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    return `${year}-${month}-${day}`;
}

function formatDateTime(value) {
    if (!value) return "---";
    return String(value).replace("T", " ").slice(0, 16);
}

function escapeHtml(str) {
    if (str === null || str === undefined) return "";
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

function showToast(message, type = "success") {
    const container = document.getElementById("toast-container");
    const toastEl = document.createElement("div");
    toastEl.className = `toast align-items-center text-bg-${type} border-0`;
    toastEl.setAttribute("role", "alert");
    toastEl.innerHTML = `
        <div class="d-flex">
            <div class="toast-body fw-semibold">${escapeHtml(message)}</div>
            <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast"></button>
        </div>
    `;
    container.appendChild(toastEl);
    const toast = new bootstrap.Toast(toastEl, { delay: 3500 });
    toast.show();
    toastEl.addEventListener("hidden.bs.toast", () => toastEl.remove());
}
