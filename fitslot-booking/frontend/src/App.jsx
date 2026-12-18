import { useEffect, useRef, useState } from "react";
import { cancelBooking, checkInBooking, createBooking, fetchBooking, fetchBookings, fetchHealth, fetchMonthlyReport, fetchTrainers, markNoShow, rescheduleBooking } from "./api/bookingsApi";

const INITIAL_FORM = {
  trainerId: "",
  memberName: "",
  sessionDate: null,
  startTime: "09:00",
};

const STATUS_LABELS = {
  BOOKED: "Đã đặt",
  CHECKED_IN: "Đã đến tập",
  CANCELLED: "Đã huỷ",
};

const CATEGORY_LABELS = {
  YOGA: "Yoga",
  BOXING: "Boxing",
  FITNESS: "Thể hình",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("");
  const [trainers, setTrainers] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", category: "" });
  const [banner, setBanner] = useState(null);
  const [detail, setDetail] = useState(null);
  const detailPanel = useRef(null);
  const [reschedule, setReschedule] = useState({ newDate: "", newStartTime: "" });
  const [cancelledBy, setCancelledBy] = useState("MEMBER");
  const [reportMonth, setReportMonth] = useState(null);
  const [report, setReport] = useState(null);
  const trainerId = form.trainerId || trainers[0]?.id || "";
  const sessionDate = form.sessionDate ?? today;
  const selectedMonth = reportMonth ?? today.slice(0, 7);

  useEffect(() => {
    detailPanel.current?.scrollIntoView({ block: "nearest" });
  }, [detail]);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, bookingsData] = await Promise.all([fetchHealth(), fetchBookings(nextFilters)]);
      setToday(healthData.today);
      setBookings(bookingsData.bookings);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchTrainers()
      .then((data) => setTrainers(data.trainers))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, sessionDate, trainerId: Number(trainerId) });
      setBanner({ type: "ok", text: `Đã đặt buổi #${data.booking.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  async function showDetail(id) {
    try {
      const data = await fetchBooking(id);
      setDetail(data);
      setReschedule({ newDate: data.booking.sessionDate, newStartTime: data.booking.startTime });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function runAction(action, successText, id = detail?.booking.id) {
    try {
      await action();
      setBanner({ type: "ok", text: successText });
      await refreshList();
      if (id) await showDetail(id);
      if (report) setReport(await fetchMonthlyReport(report.month));
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function loadReport(event) {
    event.preventDefault();
    try {
      setReport(await fetchMonthlyReport(selectedMonth));
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>FitSlot</h1>
      <div className="meta">Quản lý đặt buổi tập với huấn luyện viên · Ngày hệ thống: {today}</div>

      {banner && <div role="status" className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Đặt buổi tập</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select aria-label="Huấn luyện viên" required value={trainerId} onChange={(e) => setForm({ ...form, trainerId: e.target.value })}>
            {trainers.map((trainer) => (
              <option key={trainer.id} value={trainer.id}>
                {trainer.name} - {CATEGORY_LABELS[trainer.category]} ({money(trainer.sessionPrice)}, {trainer.sessionMinutes} phút)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên học viên"
            value={form.memberName}
            onChange={(e) => setForm({ ...form, memberName: e.target.value })}
          />
          <span />
          <label>
            Ngày tập <input required type="date" min={today} value={sessionDate} onChange={(e) => setForm({ ...form, sessionDate: e.target.value })} />
          </label>
          <label>
            Giờ bắt đầu <input type="time" step="1800" value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
          </label>
          <button type="submit">Đặt buổi</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select aria-label="Trạng thái" value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select aria-label="Loại lớp" value={filters.category} onChange={(e) => changeFilter("category", e.target.value)}>
            <option value="">Tất cả loại lớp</option>
            {Object.entries(CATEGORY_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Huấn luyện viên</th><th>Loại</th><th>Học viên</th><th>Ngày</th><th>Giờ</th><th>Giá buổi</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.trainer?.name}</td>
                <td>{CATEGORY_LABELS[booking.trainer?.category]}</td>
                <td>{booking.memberName}</td>
                <td>{booking.sessionDate}</td>
                <td>{booking.startTime} - {booking.endTime}</td>
                <td>{money(booking.price)}</td>
                <td>{STATUS_LABELS[booking.status] || booking.status}</td>
                <td className="actions">
                  <button className="secondary" onClick={() => showDetail(booking.id)}>Chi tiết</button>
                  {booking.status === "BOOKED" && booking.sessionDate === today &&
                    <button onClick={() => runAction(() => checkInBooking(booking.id), `Đã check-in #${booking.id}`, booking.id)}>Check-in</button>}
                  {booking.status === "BOOKED" && booking.sessionDate < today &&
                    <button onClick={() => runAction(() => markNoShow(booking.id), `Đã ghi vắng mặt #${booking.id}`, booking.id)}>Vắng mặt</button>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {detail && <div className="card" ref={detailPanel}>
        <div className="section-heading"><h3>Buổi #{detail.booking.id}: {detail.booking.memberName}</h3><button className="secondary" onClick={() => setDetail(null)}>Đóng</button></div>
        <p>{detail.booking.sessionDate} · {detail.booking.startTime}–{detail.booking.endTime} · {STATUS_LABELS[detail.booking.status]}</p>
        <p>Giá {money(detail.booking.price)} · Phí đổi lịch {money(detail.booking.rescheduleFee)} · Phí huỷ {money(detail.booking.cancelFee)} · Hoàn {money(detail.booking.refundAmount)}</p>
        <h4>Lịch sử đổi lịch</h4>
        {detail.history.length === 0 ? <p>Chưa có lần đổi lịch được ghi.</p> : <ul>
          {detail.history.map((entry) => <li key={entry.id}>
            {entry.oldDate} {entry.oldStartTime} → {entry.newDate} {entry.newStartTime}; phí {money(entry.fee)} (ngày {entry.createdAt})
          </li>)}
        </ul>}
        {detail.booking.status === "BOOKED" && detail.booking.sessionDate > today && <>
          <form className="inline-form" onSubmit={(event) => { event.preventDefault(); runAction(() => rescheduleBooking(detail.booking.id, reschedule), `Đã đổi lịch #${detail.booking.id}`); }}>
            <label>Ngày mới <input type="date" value={reschedule.newDate} onChange={(e) => setReschedule({ ...reschedule, newDate: e.target.value })} /></label>
            <label>Giờ mới <input type="time" step="1800" value={reschedule.newStartTime} onChange={(e) => setReschedule({ ...reschedule, newStartTime: e.target.value })} /></label>
            <button type="submit">Đổi lịch</button>
          </form>
        </>}
        {detail.booking.status === "BOOKED" && detail.booking.sessionDate >= today && <div className="inline-form">
          <label>Bên huỷ <select value={cancelledBy} onChange={(e) => setCancelledBy(e.target.value)}><option value="MEMBER">Học viên</option><option value="GYM">Phòng tập</option></select></label>
          <button onClick={() => runAction(() => cancelBooking(detail.booking.id, cancelledBy), `Đã huỷ #${detail.booking.id}`)}>Huỷ buổi</button>
        </div>}
      </div>}

      <div className="card">
        <h3>Báo cáo theo tháng</h3>
        <form className="inline-form" onSubmit={loadReport}>
          <label>Tháng <input type="month" value={selectedMonth} onChange={(e) => setReportMonth(e.target.value)} /></label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {report && <><p>Tháng {report.month}</p><table><thead><tr><th>Loại lớp</th><th>Đã tập</th><th>Đã huỷ</th><th>Doanh thu</th></tr></thead><tbody>
          {report.categories.map((row) => <tr key={row.category}><td>{CATEGORY_LABELS[row.category]}</td><td>{row.checkedInCount}</td><td>{row.cancelledCount}</td><td>{money(row.revenue)}</td></tr>)}
        </tbody></table></>}
      </div>
    </div>
  );
}
