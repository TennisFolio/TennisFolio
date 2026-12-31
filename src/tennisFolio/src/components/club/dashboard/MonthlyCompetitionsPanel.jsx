import { Link } from 'react-router-dom';

function parseCompetitionDate(startAt) {
  if (!startAt) return null;

  const [date] = startAt.split('T');
  const [, month, day] = date.split('-');
  return month && day ? { month: Number(month), day } : null;
}

function MonthlyCompetitionsPanel({ competitions, year, month }) {
  return (
    <article className="club-dashboard-card club-dashboard-competition-panel">
      <header className="club-dashboard-section-header club-dashboard-competition-heading">
        <div>
          <h2>이달 대진표 <span className="club-dashboard-competition-count">{competitions.length}개</span></h2>
          <p>{year}년 {month}월에 등록된 대진표입니다.</p>
        </div>
      </header>
      {competitions.length === 0 ? (
        <p className="club-dashboard-empty">이달에 등록된 대진표가 없습니다.</p>
      ) : (
        <ul className="club-dashboard-competition-list">
          {competitions.map((competition) => {
            const date = parseCompetitionDate(competition.startAt);
            return (
              <li className="club-dashboard-competition-item" key={competition.publicId}>
                <Link className="club-dashboard-competition-link" to={`/competitions/${competition.publicId}`}>
                  <span className="club-dashboard-competition-date" aria-label={date ? `${date.month}월 ${Number(date.day)}일` : '날짜 미정'}>
                    {date ? (
                      <>
                        <span className="club-dashboard-competition-month">{date.month}월</span>
                        <strong className="club-dashboard-competition-day">{date.day}</strong>
                      </>
                    ) : <span className="club-dashboard-competition-month">미정</span>}
                  </span>
                  <span className="club-dashboard-competition-info">
                    <strong className="club-dashboard-competition-title">{competition.title}</strong>
                    <span className="club-dashboard-competition-people">
                      <span>회원 <b>{competition.memberRegistrationCount}</b></span>
                      <span>게스트 <b>{competition.guestRegistrationCount}</b></span>
                    </span>
                  </span>
                  <svg className="club-dashboard-competition-arrow" aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                    <path d="m9 5 7 7-7 7" />
                  </svg>
                </Link>
              </li>
            );
          })}
        </ul>
      )}
    </article>
  );
}

export default MonthlyCompetitionsPanel;
