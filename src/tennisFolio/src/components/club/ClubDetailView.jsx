import { genderLabel } from './clubUtils';


function formatCompetitionMonth(monthValue) {
  const [year, month] = monthValue.split('-').map(Number);
  return `${year}년 ${month}월`;
}

function ClubDetailView({
  club,
  isAdmin,
  activeTab,
  members,
  sortedMembers,
  visibleCompetitions,
  selectedCompetitionMonth,
  memberQuery,
  isMembersLoading,
  isCompetitionsLoading,
  onChangeTab,
  onPreviousCompetitionMonth,
  onNextCompetitionMonth,
  onChangeMemberQuery,
  onEditClub,
  onOpenDashboard,
  onAddCompetition,
  onOpenCompetition,
  onDeleteCompetition,
  onOpenMemberManagement,
  onBackToClubs,
}) {
  return (
    <>
      <header className="club-page-head club-detail-head">
        <h1>{club.name}</h1>
        <p className="club-description">{club.description}</p>
        <div className="club-chips">
          <span className="club-chip">클럽원 {club.memberCount}명</span>
        </div>
        {isAdmin && (
          <div className="club-page-actions">
            <button className="club-button full accent" type="button" onClick={onOpenDashboard}>
              대시보드
            </button>
            <button className="club-button full" type="button" onClick={onEditClub}>
              클럽 정보 수정
            </button>
          </div>
        )}
      </header>

      <div className="club-tabs">
        <button
          className={`club-button ${activeTab === 'competitions' ? 'primary' : ''}`}
          type="button"
          onClick={() => onChangeTab('competitions')}
        >
          대진표
        </button>
        <button
          className={`club-button ${activeTab === 'members' ? 'primary' : ''}`}
          type="button"
          onClick={() => onChangeTab('members')}
        >
          클럽원
        </button>
      </div>

      {activeTab === 'competitions' && (
        <section className="club-section">
          <div className="club-section-title">
            <h2>대진표</h2>
            <div className="club-competition-actions">
              <div className="club-dashboard-month-nav" aria-label="대진표 월 이동">
                <button type="button" aria-label="이전 달" onClick={onPreviousCompetitionMonth}>
                  ‹
                </button>
                <strong>{formatCompetitionMonth(selectedCompetitionMonth)}</strong>
                <button type="button" aria-label="다음 달" onClick={onNextCompetitionMonth}>
                  ›
                </button>
              </div>
              {isAdmin && (
                <button
                  className="club-button small accent"
                  type="button"
                  onClick={onAddCompetition}
                >
                  대진표 추가
                </button>
              )}
            </div>
          </div>
          {isCompetitionsLoading && (
            <div className="club-scroll-list club-competition-list">
              <article className="club-row">
                <p className="club-row-sub">대진표 목록을 불러오는 중입니다.</p>
              </article>
            </div>
          )}
          {!isCompetitionsLoading && visibleCompetitions.length === 0 && (
            <div className="club-scroll-list club-competition-list">
              <article className="club-row">
                <p className="club-row-sub">
                  {formatCompetitionMonth(selectedCompetitionMonth)}에 등록된 대진표가 없습니다.
                </p>
              </article>
            </div>
          )}
          {!isCompetitionsLoading && visibleCompetitions.length > 0 && (
            <div className="club-scroll-list club-competition-list">
              {visibleCompetitions.map((competition) => <article className="club-row club-competition-summary-row" key={competition.publicId}>
                <div className="club-competition-summary"><strong className="club-row-title">{competition.name}</strong><p className="club-row-sub">{competition.startAt?.replace('T', ' ')} · 참가 {(competition.maleCount ?? 0) + (competition.femaleCount ?? 0)}명</p></div>
                <div className="club-competition-row-actions">
                  <button className="club-button small" type="button" onClick={() => onOpenCompetition(competition)}>대진표 보기</button>
                  {isAdmin && <button className="club-button small club-competition-delete" type="button" aria-label={`${competition.name} 삭제`} onClick={() => onDeleteCompetition(competition)}>삭제</button>}
                </div>
              </article>)}
            </div>
          )}
        </section>
      )}

      {activeTab === 'members' && (
        <section className="club-section">
          <div className="club-section-title">
            <h2>클럽원</h2>
            {isAdmin ? (
              <button className="club-button small accent" type="button" onClick={onOpenMemberManagement}>
                회원 관리
              </button>
            ) : (
              <span>{members.length}명</span>
            )}
          </div>
          <input
            className="club-search"
            value={memberQuery}
            onChange={(event) => onChangeMemberQuery(event.target.value)}
            placeholder="이름 검색"
          />

          <div className="club-member-compact-list club-scroll-list">
            {isMembersLoading && (
              <div className="club-member-compact-row">
                <span className="club-member-compact-main">
                  <span className="club-member-compact-name">
                    클럽원 목록을 불러오는 중입니다.
                  </span>
                </span>
              </div>
            )}
            {!isMembersLoading && members.length === 0 && (
              <div className="club-member-compact-row">
                <span className="club-member-compact-main">
                  <span className="club-member-compact-name">
                    표시할 클럽원이 없습니다.
                  </span>
                </span>
              </div>
            )}
            {!isMembersLoading &&
              sortedMembers.map((member) => (
                <div className="club-member-compact-row" key={member.id}>
                  <span className="club-member-compact-main">
                    <span className="club-member-compact-name">{member.name}</span>
                    <span className="club-member-compact-sub">
                      {member.skillTierName ?? '미정'}
                    </span>
                  </span>
                  <span
                    className={`club-chip ${
                      member.gender === 'FEMALE' ? 'female' : 'male'
                    }`}
                  >
                    {genderLabel(member.gender)}
                  </span>
                </div>
              ))}
          </div>
        </section>
      )}

      <button className="club-button full" type="button" onClick={onBackToClubs}>
        클럽 목록
      </button>
    </>
  );
}

export default ClubDetailView;
