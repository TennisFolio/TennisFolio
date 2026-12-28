export default function ClubCompetitionReadiness({ readiness }) {
  return <section id="club-competition-readiness" className="competition-panel club-competition-readiness" aria-labelledby="club-readiness-heading">
    <div className="competition-section-heading"><h2 id="club-readiness-heading">생성 전 확인</h2></div>
    <div role="status" aria-live="polite">
      <dl className="club-readiness-summary">
        <div><dt>참가 인원</dt><dd>{readiness.participantCount}명</dd></div>
        <div><dt>성별 구성</dt><dd>남 {readiness.maleCount}명 / 여 {readiness.femaleCount}명</dd></div>
      </dl>
      {readiness.canSubmit && <p className="club-readiness-status ready">입력 조건 충족</p>}
    </div>
    {readiness.issues.length > 0 && <ul className="club-readiness-issues">
      {readiness.issues.map(issue => <li key={issue}>
        <svg className="club-readiness-issue-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M10.3 3.9 1.8 18.5a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0Z" />
          <path d="M12 9v4m0 4h.01" />
        </svg>
        <span>{issue}</span>
      </li>)}
    </ul>}
  </section>;
}
