import { useEffect, useState } from "react";
import {
  completeSession,
  confirmSession,
  createSession,
  extendSession,
  fetchHealth,
  fetchSessionExtensions,
  fetchSessionReport,
  fetchSessions,
  fetchStudents,
  fetchTutors,
} from "./api/sessionsApi";

const INITIAL_FORM = {
  tutorId: "1",
  studentId: "1",
  sessionDate: "2026-12-29",
  startTime: "10:00",
  hours: "1",
};

const STATUS_LABELS = {
  PENDING: "Chờ xác nhận",
  CONFIRMED: "Đã xác nhận",
  COMPLETED: "Đã học xong",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

function estimateExtensionFee(session, extraHours) {
  if (!session?.startTime || !session?.tutor?.hourlyRate) return 0;
  const startHour = Number(String(session.startTime).split(":")[0]);
  const currentEndHour = startHour + Number(session.hours || 0);
  const rate = Number(session.tutor.hourlyRate);
  let total = 0;
  for (let i = 0; i < extraHours; i += 1) {
    const slotStart = currentEndHour + i;
    total += slotStart < 18 ? rate : Math.floor((rate * 3) / 2);
  }
  return total;
}

function estimateNewEndTime(session, extraHours) {
  if (!session?.startTime) return "";
  const startHour = Number(String(session.startTime).split(":")[0]);
  const newEndHour = startHour + Number(session.hours || 0) + Number(extraHours || 0);
  return `${String(newEndHour).padStart(2, "0")}:00`;
}

function estimateCompletionPreview(session, actualHoursRaw, pointsUsedRaw) {
  const bookedHours = Number(session?.hours || 1);
  const actualHours = Math.max(1, Math.min(bookedHours, Number(actualHoursRaw) || bookedHours));
  const rate = Number(session?.tutor?.hourlyRate || 0);
  const isShortened = actualHours < bookedHours;
  const totalAmount = isShortened
    ? actualHours * rate
    : Number(session?.price || 0) + Number(session?.extensionFee || 0);
  const maxByRate = Math.floor((totalAmount * 30) / 100000);
  const studentPoints = Number(session?.student?.points || 0);
  const maxAllowed = Math.min(maxByRate, studentPoints);
  const parsedPoints = Number.parseInt(String(pointsUsedRaw ?? "0"), 10);
  const usedPoints = Number.isNaN(parsedPoints) || parsedPoints < 0 ? 0 : parsedPoints;
  const paidAmount = Math.max(0, totalAmount - usedPoints * 1000);
  const pointsEarned = Math.floor(paidAmount / 10000);
  const projectedPoints = studentPoints - usedPoints + pointsEarned;
  return {
    actualHours,
    isShortened,
    totalAmount,
    maxByRate,
    studentPoints,
    maxAllowed,
    paidAmount,
    pointsEarned,
    projectedPoints,
  };
}

export default function App() {
  const [today, setToday] = useState("...");
  const [tutors, setTutors] = useState([]);
  const [students, setStudents] = useState([]);
  const [sessions, setSessions] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", studentId: "" });
  const [banner, setBanner] = useState(null);
  const [extendingSession, setExtendingSession] = useState(null);
  const [extraHours, setExtraHours] = useState("1");
  const [historySession, setHistorySession] = useState(null);
  const [extensionHistory, setExtensionHistory] = useState([]);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [completingSession, setCompletingSession] = useState(null);
  const [completeForm, setCompleteForm] = useState({ pointsUsed: "0", actualHours: "1" });
  const [reportRange, setReportRange] = useState({ from: "", to: "" });
  const [report, setReport] = useState(null);

  async function refreshList(nextFilters = filters) {
    try {
      const [healthData, sessionsData, studentsData] = await Promise.all([
        fetchHealth(),
        fetchSessions(nextFilters),
        fetchStudents(),
      ]);
      setToday(healthData.today);
      setSessions(sessionsData.sessions);
      setStudents(studentsData.students);
      setReportRange((prev) =>
        prev.from || prev.to ? prev : { from: healthData.today, to: healthData.today }
      );
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchTutors()
      .then((tutorsData) => setTutors(tutorsData.tutors))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createSession({
        ...form,
        tutorId: Number(form.tutorId),
        studentId: Number(form.studentId),
        hours: Number(form.hours),
      });
      setBanner({ type: "ok", text: `Đã đặt buổi #${data.session.id}` });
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

  async function handleConfirm(sessionId) {
    try {
      const data = await confirmSession(sessionId);
      setBanner({ type: "ok", text: `Đã xác nhận buổi #${data.session.id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  function openExtendPanel(session) {
    setCompletingSession(null);
    setExtendingSession(session);
    setExtraHours("1");
  }

  function openCompletePanel(session) {
    setExtendingSession(null);
    setCompletingSession(session);
    setCompleteForm({
      pointsUsed: "0",
      actualHours: String(session.hours),
    });
  }

  async function handleCompleteSubmit(event) {
    event.preventDefault();
    if (!completingSession) return;
    try {
      const payload = {
        pointsUsed: completeForm.pointsUsed === "" ? 0 : Number(completeForm.pointsUsed),
        actualHours: Number(completeForm.actualHours),
      };
      const data = await completeSession(completingSession.id, payload);
      setBanner({
        type: "ok",
        text: `Đã hoàn thành buổi #${data.session.id} · Thực trả: ${money(data.session.paidAmount)} · Tích luỹ: +${data.session.pointsEarned} điểm · Điểm mới học viên: ${data.studentPoints}`,
      });
      setCompletingSession(null);
      await refreshList();
      if (report && reportRange.from && reportRange.to) {
        const refreshedReport = await fetchSessionReport(reportRange);
        setReport(refreshedReport);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleFetchReport(event) {
    event.preventDefault();
    try {
      const data = await fetchSessionReport(reportRange);
      setReport(data);
      setBanner(null);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleExtendSubmit(event) {
    event.preventDefault();
    if (!extendingSession) return;
    try {
      const added = Number(extraHours);
      const data = await extendSession(extendingSession.id, added);
      setBanner({
        type: "ok",
        text: `Đã thêm ${added} giờ cho buổi #${data.session.id} (phí thêm: ${money(data.fee)})`,
      });
      setExtendingSession(null);
      setHistorySession(data.session);
      setExtensionHistory(data.history || []);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(session) {
    setHistorySession(session);
    setHistoryLoading(true);
    try {
      const data = await fetchSessionExtensions(session.id);
      setExtensionHistory(data.history || []);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
      setExtensionHistory([]);
    } finally {
      setHistoryLoading(false);
    }
  }

  return (
    <div>
      <h1>TutorHub</h1>
      <div className="meta">Quản lý buổi học gia sư · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Đặt buổi học</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.tutorId} onChange={(e) => setForm({ ...form, tutorId: e.target.value })}>
            {tutors.map((tutor) => (
              <option key={tutor.id} value={tutor.id}>
                {tutor.name} - {tutor.subject} ({money(tutor.hourlyRate)}/giờ)
              </option>
            ))}
          </select>
          <select value={form.studentId} onChange={(e) => setForm({ ...form, studentId: e.target.value })}>
            {students.map((student) => (
              <option key={student.id} value={student.id}>
                {student.name} ({student.points} điểm)
              </option>
            ))}
          </select>
          <span />
          <label>
            Ngày học <input type="date" value={form.sessionDate} onChange={(e) => setForm({ ...form, sessionDate: e.target.value })} />
          </label>
          <label>
            Giờ bắt đầu <input value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
          </label>
          <label>
            Số giờ{" "}
            <select value={form.hours} onChange={(e) => setForm({ ...form, hours: e.target.value })}>
              <option value="1">1</option>
              <option value="2">2</option>
              <option value="3">3</option>
            </select>
          </label>
          <button type="submit">Đặt buổi</button>
        </form>
      </div>

      {extendingSession && (
        <div className="card highlight-card">
          <h3>Thêm giờ cho buổi #{extendingSession.id}</h3>
          <div className="submeta">
            {extendingSession.tutor?.name} · {extendingSession.student?.name} · {extendingSession.sessionDate} ·{" "}
            {extendingSession.startTime} – {extendingSession.endTime} ({extendingSession.hours} giờ) · Đã thêm{" "}
            {extendingSession.extensionCount}/2 lần
          </div>
          <form className="inline-form" onSubmit={handleExtendSubmit}>
            <label>
              Số giờ thêm{" "}
              <select value={extraHours} onChange={(e) => setExtraHours(e.target.value)}>
                <option value="1">+1 giờ</option>
                <option value="2">+2 giờ</option>
              </select>
            </label>
            <span className="preview-text">
              Kết thúc mới dự kiến: <strong>{estimateNewEndTime(extendingSession, Number(extraHours))}</strong> · Phí thêm dự kiến:{" "}
              <strong>{money(estimateExtensionFee(extendingSession, Number(extraHours)))}</strong>
            </span>
            <button type="submit">Lưu thêm giờ</button>
            <button type="button" className="secondary" onClick={() => setExtendingSession(null)}>
              Đóng
            </button>
          </form>
        </div>
      )}

      {completingSession && (() => {
        const preview = estimateCompletionPreview(
          completingSession,
          completeForm.actualHours,
          completeForm.pointsUsed
        );
        const hourOptions = Array.from({ length: completingSession.hours }, (_, idx) => idx + 1);
        return (
          <div className="card highlight-card">
            <h3>Hoàn thành buổi #{completingSession.id}</h3>
            <div className="submeta">
              {completingSession.tutor?.name} ({money(completingSession.tutor?.hourlyRate)}/giờ) ·{" "}
              {completingSession.student?.name} (Điểm hiện có: <strong>{preview.studentPoints}</strong>) ·{" "}
              {completingSession.sessionDate} · {completingSession.startTime} – {completingSession.endTime} ({completingSession.hours} giờ)
            </div>
            <form className="inline-form" onSubmit={handleCompleteSubmit}>
              <label>
                Số giờ thực dạy{" "}
                <select
                  value={completeForm.actualHours}
                  onChange={(e) => setCompleteForm({ ...completeForm, actualHours: e.target.value })}
                >
                  {hourOptions.map((h) => (
                    <option key={h} value={h}>
                      {h} giờ{h === completingSession.hours ? " (đủ giờ)" : " (rút ngắn)"}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                Điểm sử dụng{" "}
                <input
                  type="number"
                  min="0"
                  step="1"
                  value={completeForm.pointsUsed}
                  onChange={(e) => setCompleteForm({ ...completeForm, pointsUsed: e.target.value })}
                />
              </label>
              <button type="submit">Xác nhận hoàn thành</button>
              <button type="button" className="secondary" onClick={() => setCompletingSession(null)}>
                Đóng
              </button>
            </form>
            <div className="preview-box">
              {preview.isShortened && (
                <div className="submeta">
                  Áp dụng rút ngắn buổi học do gia sư: tính lại tổng tiền theo {preview.actualHours} giờ thực dạy (không tính phí thêm giờ).
                </div>
              )}
              <div>
                Tổng tiền: <strong>{money(preview.totalAmount)}</strong> · Trần điểm 30%:{" "}
                <strong>{preview.maxByRate} điểm</strong> (tối đa dùng được: <strong>{preview.maxAllowed} điểm</strong>)
              </div>
              <div>
                Thực trả dự kiến: <strong>{money(preview.paidAmount)}</strong> · Tích luỹ:{" "}
                <strong>+{preview.pointsEarned} điểm</strong> · Điểm mới học viên:{" "}
                <strong>{preview.projectedPoints} điểm</strong>
              </div>
            </div>
          </div>
        );
      })()}

      {historySession && (
        <div className="card">
          <div className="panel-header">
            <h3>Lịch sử thêm giờ — Buổi #{historySession.id} ({historySession.sessionDate})</h3>
            <button type="button" className="secondary" onClick={() => setHistorySession(null)}>
              Đóng
            </button>
          </div>
          {historyLoading ? (
            <div className="submeta">Đang tải lịch sử...</div>
          ) : extensionHistory.length === 0 ? (
            <div className="submeta">Chưa có bản ghi lịch sử thêm giờ trong cơ sở dữ liệu cho buổi này.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Lần</th><th>Kết thúc cũ</th><th>Kết thúc mới</th><th>Số giờ thêm</th><th>Phí thêm</th><th>Ngày thêm</th>
                </tr>
              </thead>
              <tbody>
                {extensionHistory.map((item, idx) => (
                  <tr key={item.id}>
                    <td>#{idx + 1}</td>
                    <td>{item.oldEndTime}</td>
                    <td>{item.newEndTime}</td>
                    <td>+{item.extraHours} giờ</td>
                    <td>{money(item.fee)}</td>
                    <td>{item.createdDate}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}

      <div className="card">
        <div className="filter-row">
          <select
            aria-label="Lọc theo học viên"
            value={filters.studentId}
            onChange={(e) => changeFilter("studentId", e.target.value)}
          >
            <option value="">Tất cả học viên</option>
            {students.map((student) => (
              <option key={student.id} value={student.id}>
                {student.name} ({student.points} điểm)
              </option>
            ))}
          </select>
          <select
            aria-label="Lọc theo trạng thái"
            value={filters.status}
            onChange={(e) => changeFilter("status", e.target.value)}
          >
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Gia sư</th><th>Học viên</th><th>Ngày học</th><th>Giờ</th><th>Tiền</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {sessions.map((session) => (
              <tr key={session.id}>
                <td>{session.id}</td>
                <td>{session.tutor?.name}</td>
                <td>
                  {session.student?.name}
                  <div className="subtext">{session.student?.points ?? 0} điểm</div>
                </td>
                <td>{session.sessionDate}</td>
                <td>
                  {session.startTime} – {session.endTime} ({session.hours} giờ)
                  {session.extensionCount > 0 && (
                    <div className="subtext">Đã thêm {session.extensionCount} lần</div>
                  )}
                </td>
                <td>
                  {money(session.status === "COMPLETED" ? session.paidAmount : session.price + session.extensionFee)}
                  {session.status === "COMPLETED" ? (
                    <div className="subtext">
                      Dùng {session.pointsUsed}đ · +{session.pointsEarned}đ · Xong {session.completedDate}
                    </div>
                  ) : (
                    session.extensionFee > 0 && (
                      <div className="subtext">Gốc {money(session.price)} + Thêm {money(session.extensionFee)}</div>
                    )
                  )}
                </td>
                <td>{STATUS_LABELS[session.status] || session.status}</td>
                <td>
                  <div className="actions-cell">
                    {session.status === "PENDING" && (
                      <button type="button" onClick={() => handleConfirm(session.id)}>
                        Xác nhận
                      </button>
                    )}
                    {(session.status === "PENDING" || session.status === "CONFIRMED") && (
                      <button type="button" className="secondary" onClick={() => openExtendPanel(session)}>
                        Thêm giờ
                      </button>
                    )}
                    {session.status === "CONFIRMED" && today !== "..." && session.sessionDate <= today && (
                      <button type="button" onClick={() => openCompletePanel(session)}>
                        Hoàn thành
                      </button>
                    )}
                    <button type="button" className="ghost" onClick={() => handleViewHistory(session)}>
                      Lịch sử{session.extensionCount > 0 ? ` (${session.extensionCount})` : ""}
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h3>Báo cáo buổi học</h3>
        <form className="inline-form" onSubmit={handleFetchReport}>
          <label>
            Từ ngày{" "}
            <input
              type="date"
              value={reportRange.from}
              onChange={(e) => setReportRange({ ...reportRange, from: e.target.value })}
            />
          </label>
          <label>
            Đến ngày{" "}
            <input
              type="date"
              value={reportRange.to}
              onChange={(e) => setReportRange({ ...reportRange, to: e.target.value })}
            />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {report && (
          <div className="report-grid">
            <div className="stat-box">
              <div className="stat-label">Buổi hoàn thành</div>
              <div className="stat-value">{report.completedCount}</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Buổi đã huỷ</div>
              <div className="stat-value">{report.cancelledCount}</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Tỷ lệ huỷ</div>
              <div className="stat-value">{report.cancellationRate}%</div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Doanh thu</div>
              <div className="stat-value">{money(report.revenue)}</div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
