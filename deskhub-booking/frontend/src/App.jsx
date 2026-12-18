import { useEffect, useState } from "react";
import {
  checkInBooking,
  checkoutBooking,
  createBooking,
  extendBooking,
  fetchBookingDetail,
  fetchBookings,
  fetchHealth,
  fetchMonthlyReport,
  fetchZones,
} from "./api/bookingsApi";

const INITIAL_FORM = {
  zoneId: "1",
  customerName: "",
  startDate: "2026-12-20",
  endDate: "2026-12-21",
};

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  ACTIVE: "Đang ngồi",
  COMPLETED: "Đã trả chỗ",
  CANCELLED: "Đã huỷ",
};

const ZONE_TYPE_LABELS = {
  OPEN: "Khu mở (OPEN)",
  QUIET: "Khu yên tĩnh (QUIET)",
  PRIVATE: "Phòng riêng (PRIVATE)",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [zones, setZones] = useState([]);
  const [bookings, setBookings] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", zoneType: "", q: "" });
  const [banner, setBanner] = useState(null);
  const [extendTarget, setExtendTarget] = useState(null);
  const [extraDays, setExtraDays] = useState("1");
  const [historyDetail, setHistoryDetail] = useState(null);
  const [checkoutTarget, setCheckoutTarget] = useState(null);
  const [cardReturned, setCardReturned] = useState(true);
  const [reportMonth, setReportMonth] = useState("2026-11");
  const [report, setReport] = useState(null);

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
    fetchZones()
      .then((data) => setZones(data.zones))
      .catch((err) => setBanner({ type: "err", text: err.message }));
    loadReport("2026-11");
  }, []);

  async function loadReport(month = reportMonth) {
    try {
      const data = await fetchMonthlyReport(month);
      setReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createBooking({ ...form, zoneId: Number(form.zoneId) });
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.booking.id}` });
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

  async function handleCheckIn(id) {
    try {
      await checkInBooking(id);
      setBanner({ type: "ok", text: `Đã check-in đơn #${id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleExtendSubmit(event) {
    event.preventDefault();
    if (!extendTarget) return;
    try {
      const days = Number(extraDays);
      const data = await extendBooking(extendTarget.id, days);
      setBanner({
        type: "ok",
        text: `Đã gia hạn đơn #${extendTarget.id} thêm ${days} ngày (phí ${money(data.fee)})`,
      });
      setExtendTarget(null);
      setExtraDays("1");
      setHistoryDetail({ booking: data.booking, history: data.history });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(id) {
    try {
      const data = await fetchBookingDetail(id);
      setHistoryDetail(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCheckoutSubmit(event) {
    event.preventDefault();
    if (!checkoutTarget) return;
    try {
      const data = await checkoutBooking(checkoutTarget.id, cardReturned);
      const b = data.booking;
      const settlement =
        b.extraCharge > 0
          ? `thu thêm ${money(b.extraCharge)}`
          : `hoàn cọc ${money(b.refundAmount)}`;
      setBanner({
        type: "ok",
        text: `Đã trả chỗ đơn #${b.id}: quá hạn ${money(b.overstayFee)}, phí thẻ ${money(b.cardFee)}, ${settlement}`,
      });
      setCheckoutTarget(null);
      await refreshList();
      await loadReport(reportMonth);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>DeskHub</h1>
      <div className="meta">Quản lý thuê chỗ ngồi co-working · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn thuê chỗ</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.zoneId} onChange={(e) => setForm({ ...form, zoneId: e.target.value })}>
            {zones.map((zone) => (
              <option key={zone.id} value={zone.id}>
                {zone.name} ({money(zone.dailyRate)}/ngày, {zone.seatCount} chỗ)
              </option>
            ))}
          </select>
          <input
            placeholder="Tên khách"
            value={form.customerName}
            onChange={(e) => setForm({ ...form, customerName: e.target.value })}
          />
          <span />
          <label>
            Từ ngày <input type="date" value={form.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          </label>
          <label>
            Đến ngày <input type="date" value={form.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
          </label>
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.zoneType} onChange={(e) => changeFilter("zoneType", e.target.value)}>
            <option value="">Tất cả loại khu</option>
            {Object.entries(ZONE_TYPE_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <input placeholder="Tìm tên khách" value={filters.q} onChange={(e) => changeFilter("q", e.target.value)} />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Khu</th><th>Khách</th><th>Thời gian</th><th>Tiền thuê</th><th>Cọc</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {bookings.map((booking) => (
              <tr key={booking.id}>
                <td>{booking.id}</td>
                <td>{booking.zone?.name} ({booking.zone?.zoneType})</td>
                <td>{booking.customerName}</td>
                <td>{booking.startDate} → {booking.endDate}</td>
                <td>{money(booking.bookingFee + booking.extensionFee)}</td>
                <td>{money(booking.deposit)}</td>
                <td>
                  {STATUS_LABELS[booking.status] || booking.status}
                  {booking.extensionCount > 0 ? ` (GH ${booking.extensionCount}/3)` : ""}
                </td>
                <td className="actions-cell">
                  {booking.status === "RESERVED" && (
                    <button type="button" onClick={() => handleCheckIn(booking.id)}>Check-in</button>
                  )}
                  {(booking.status === "RESERVED" || booking.status === "ACTIVE") && (
                    <button
                      type="button"
                      className="secondary"
                      onClick={() => {
                        setExtendTarget(booking);
                        setExtraDays("1");
                      }}
                    >
                      Gia hạn
                    </button>
                  )}
                  {booking.status === "ACTIVE" && (
                    <button
                      type="button"
                      onClick={() => {
                        setCheckoutTarget(booking);
                        setCardReturned(true);
                      }}
                    >
                      Trả chỗ
                    </button>
                  )}
                  <button type="button" className="secondary" onClick={() => handleViewHistory(booking.id)}>
                    Lịch sử
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {extendTarget && (
        <div className="card">
          <h3>Gia hạn đơn #{extendTarget.id} ({extendTarget.customerName})</h3>
          <form className="filter-row" onSubmit={handleExtendSubmit}>
            <label>
              Số ngày thêm (1–10):{" "}
              <input
                type="number"
                min="1"
                max="10"
                step="1"
                value={extraDays}
                onChange={(e) => setExtraDays(e.target.value)}
              />
            </label>
            <button type="submit">Xác nhận gia hạn</button>
            <button type="button" className="secondary" onClick={() => setExtendTarget(null)}>Huỷ</button>
          </form>
        </div>
      )}

      {checkoutTarget && (
        <div className="card">
          <h3>Trả chỗ đơn #{checkoutTarget.id} ({checkoutTarget.customerName})</h3>
          <form className="filter-row" onSubmit={handleCheckoutSubmit}>
            <label>
              <input
                type="radio"
                name="cardReturned"
                checked={cardReturned === true}
                onChange={() => setCardReturned(true)}
              />{" "}
              Đã trả thẻ (0 VND)
            </label>
            <label>
              <input
                type="radio"
                name="cardReturned"
                checked={cardReturned === false}
                onChange={() => setCardReturned(false)}
              />{" "}
              Mất thẻ (+200.000 VND)
            </label>
            <button type="submit">Xác nhận trả chỗ</button>
            <button type="button" className="secondary" onClick={() => setCheckoutTarget(null)}>Huỷ</button>
          </form>
        </div>
      )}

      {historyDetail && (
        <div className="card">
          <div className="header-row">
            <h3>
              Lịch sử gia hạn đơn #{historyDetail.booking.id} ({historyDetail.booking.customerName})
            </h3>
            <button type="button" className="secondary" onClick={() => setHistoryDetail(null)}>Đóng</button>
          </div>
          {historyDetail.history.length === 0 ? (
            <div className="meta">Đơn này chưa có lần gia hạn nào được ghi nhận.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th><th>Ngày cũ</th><th>Ngày mới</th><th>Số ngày thêm</th><th>Phí gia hạn</th><th>Ngày thực hiện</th>
                </tr>
              </thead>
              <tbody>
                {historyDetail.history.map((item, idx) => (
                  <tr key={item.id}>
                    <td>{idx + 1}</td>
                    <td>{item.oldEndDate}</td>
                    <td>{item.newEndDate}</td>
                    <td>{item.extraDays}</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.createdAt}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <h3>Báo cáo doanh thu theo tháng</h3>
        <div className="filter-row">
          <input
            type="month"
            value={reportMonth}
            onChange={(e) => setReportMonth(e.target.value)}
          />
          <button type="button" onClick={() => loadReport(reportMonth)}>Xem báo cáo</button>
        </div>
        {report && (
          <table>
            <thead>
              <tr>
                <th>Loại khu</th><th>Số đơn</th><th>Doanh thu</th>
              </tr>
            </thead>
            <tbody>
              {report.groups.map((g) => (
                <tr key={g.zoneType}>
                  <td>{ZONE_TYPE_LABELS[g.zoneType] || g.zoneType}</td>
                  <td>{g.bookingCount}</td>
                  <td>{money(g.revenue)}</td>
                </tr>
              ))}
              <tr>
                <td><strong>Tổng ({report.month})</strong></td>
                <td><strong>{report.totalBookings}</strong></td>
                <td><strong>{money(report.totalRevenue)}</strong></td>
              </tr>
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
