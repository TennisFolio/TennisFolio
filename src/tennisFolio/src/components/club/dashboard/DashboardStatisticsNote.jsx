function DashboardStatisticsNote() {
  const heading = (
    <>
      <svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round">
        <circle cx="12" cy="12" r="9" />
        <path d="M12 11v6M12 7h.01" />
      </svg>
      <span>운영 일시·등록 참가자 기준 통계</span>
    </>
  );
  const description = '과거 참석 응답은 합산하지 않으며, 회원 연결을 확인할 수 없는 이전 기록은 참가 통계에서 제외합니다.';

  return (
    <>
      <aside className="club-dashboard-statistics-note club-dashboard-statistics-note-desktop">
        <div className="club-dashboard-statistics-note-heading">{heading}</div>
        <p>{description}</p>
      </aside>
      <details className="club-dashboard-statistics-note club-dashboard-statistics-note-mobile">
        <summary>{heading}</summary>
        <p>{description}</p>
      </details>
    </>
  );
}

export default DashboardStatisticsNote;
