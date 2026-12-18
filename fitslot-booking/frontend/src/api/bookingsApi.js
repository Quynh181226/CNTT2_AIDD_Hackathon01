async function parseResponse(res) {
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export async function fetchHealth() {
  return parseResponse(await fetch("/api/health"));
}

export async function fetchTrainers() {
  return parseResponse(await fetch("/api/trainers"));
}

export async function fetchBookings({ status = "", category = "" } = {}) {
  const params = new URLSearchParams();
  if (status) params.set("status", status);
  if (category) params.set("category", category);
  const query = params.toString();
  return parseResponse(await fetch(`/api/bookings${query ? `?${query}` : ""}`));
}

async function post(url, payload) {
  return parseResponse(await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload || {}),
  }));
}

export async function fetchBooking(id) {
  return parseResponse(await fetch(`/api/bookings/${id}`));
}

export async function checkInBooking(id) {
  return post(`/api/bookings/${id}/check-in`);
}

export async function rescheduleBooking(id, payload) {
  return post(`/api/bookings/${id}/reschedule`, payload);
}

export async function cancelBooking(id, cancelledBy) {
  return post(`/api/bookings/${id}/cancel`, { cancelledBy });
}

export async function markNoShow(id) {
  return post(`/api/bookings/${id}/no-show`);
}

export async function fetchMonthlyReport(month) {
  const params = new URLSearchParams({ month });
  return parseResponse(await fetch(`/api/reports/monthly?${params}`));
}

export async function createBooking(payload) {
  return parseResponse(
    await fetch("/api/bookings", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}
