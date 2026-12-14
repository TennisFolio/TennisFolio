function formatCompetitionDate(startAt) {
  if (!startAt) return '-';

  const [date] = startAt.split('T');
  const [, month, day] = date.split('-');
  return month && day ? `${month}.${day}` : '-';
}

function statusLabel(status) {
  return { READY: '준비', INPROGRESS: '진행 중', COMPLETED: '완료' }[status] ?? status;
}

function MonthlyCompetitionsPanel({ competitions, year, month }) {
  return (
    <article className="club-dashboard-card club-dashboard-competition-panel">
      <header className="club-dashboard-section-header">
        <div>
          <h2>이달 대진표</h2>
          <p>{year}년 {month}월에 등록된 대진표입니다.</p>
        </div>
      </header>
      {competitions.length === 0 ? (
        <p className="club-dashboard-empty">이달에 등록된 대진표가 없습니다.</p>
      ) : (
        <div className="club-dashboard-table-wrap">
          <table className="club-dashboard-table club-dashboard-competition-table">
            <thead>
              <tr><th>날짜</th><th>대진표</th><th>등록 참가</th><th>상태</th></tr>
            </thead>
            <tbody>
              {competitions.map((competition) => (
                <tr key={competition.publicId}>
                  <td>{formatCompetitionDate(competition.startAt)}</td>
                  <td>{competition.title}</td>
                  <td>회원 {competition.memberRegistrationCount} · 게스트 {competition.guestRegistrationCount}</td>
                  <td><span className={`club-dashboard-status `}>{statusLabel(competition.status)}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </article>
  );
}

export default MonthlyCompetitionsPanel;
