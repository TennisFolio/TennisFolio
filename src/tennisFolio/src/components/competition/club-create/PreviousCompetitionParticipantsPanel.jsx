import { MAX_COMPETITION_PARTICIPANTS } from './participantSelectionUtils';

const exclusionLabels = [
  ['unverified', '이전 미검증 기록'],
  ['inactiveEntry', '비활성 참가 기록'],
  ['guest', '일회성 게스트'],
  ['unavailableMember', '현재 선택할 수 없는 회원'],
];

export default function PreviousCompetitionParticipantsPanel({ reuse, selectedCount, guestCount, busy }) {
  const memberCount = reuse.preview?.memberIds.length ?? 0;
  const overLimit = memberCount + guestCount > MAX_COMPETITION_PARTICIPANTS;

  return <section className="competition-panel club-participant-reuse" aria-labelledby="club-participant-reuse-title">
    <header className="club-participant-reuse-heading">
      <h2 id="club-participant-reuse-title">이전 참가자 재사용</h2>
      {!reuse.isOpen && <button type="button" disabled={busy} onClick={reuse.open}>이전 명단 불러오기</button>}
    </header>
    <p className="club-participant-reuse-description">이 클럽에서 최근 생성한 대진표 10개부터 표시합니다. 게스트와 경기 설정은 유지됩니다.</p>
    {reuse.feedback && <p className="club-participant-reuse-feedback" role="status">{reuse.feedback}</p>}
    {reuse.isOpen && <div className="club-participant-reuse-body" aria-busy={reuse.loading || reuse.loadingMore || reuse.previewLoading || reuse.applying}>
      {reuse.loading ? <p role="status">이전 대진표를 불러오는 중입니다.</p>
        : reuse.competitions.length > 0 ? <label className="club-participant-reuse-source">이 클럽의 대진표
          <select value={reuse.sourceId} disabled={busy || reuse.applying} onChange={event => reuse.selectSource(event.target.value)}>
            <option value="">대진표를 선택해 주세요</option>
            {reuse.competitions.map(competition => <option key={competition.publicId} value={competition.publicId}>
              {competition.name} · {competition.startAt?.replace('T', ' ') || '운영일 미정'} · {(competition.maleCount ?? 0) + (competition.femaleCount ?? 0)}명
            </option>)}
          </select>
        </label>
          : !reuse.listError && <p>불러올 클럽 대진표가 없습니다. 아래에서 참가자를 직접 선택해 주세요.</p>}
      {!reuse.loading && reuse.competitions.length > 0 && <div className="club-participant-reuse-actions">
        <span role="status">{reuse.competitions.length}개 표시</span>
        {reuse.hasNext && <button type="button" disabled={busy || reuse.loadingMore || reuse.applying} onClick={reuse.loadMore}>
          {reuse.loadingMore ? '불러오는 중…' : '이전 대진표 더 보기'}
        </button>}
        {!reuse.hasNext && <span>모든 대진표를 표시했습니다.</span>}
      </div>}
      {reuse.listError && <div>
        <p className="club-participant-reuse-error" role="alert">{reuse.listError}</p>
        {!reuse.competitions.length && <button type="button" disabled={busy || reuse.loading} onClick={reuse.open}>다시 시도</button>}
      </div>}
      {reuse.previewLoading && <p role="status">참가자를 확인하는 중입니다.</p>}
      {reuse.preview && !reuse.previewLoading && <div className="club-participant-reuse-preview">
        <p>선택한 클럽원 <strong>{selectedCount}명 → {memberCount}명</strong>으로 교체합니다.</p>
        <p>현재 입력한 게스트 {guestCount}명은 그대로 유지합니다.</p>
        <ul>{exclusionLabels.filter(([key]) => reuse.preview.excludedCounts[key] > 0).map(([key, label]) =>
          <li key={key}>{label} {reuse.preview.excludedCounts[key]}건 제외</li>)}</ul>
        {!memberCount && <p>불러올 수 있는 활성 회원이 없습니다. 기존 선택은 유지됩니다.</p>}
        {overLimit && <p className="club-participant-reuse-error" role="alert">게스트 포함 {memberCount + guestCount}명으로 최대 40명을 초과합니다. 게스트를 줄이거나 취소 후 직접 선택해 주세요.</p>}
      </div>}
      {reuse.error && <p className="club-participant-reuse-error" role="alert">{reuse.error}</p>}
      <div className="club-participant-reuse-actions">
        {reuse.preview && <button className="club-participant-reuse-apply" type="button" disabled={busy || reuse.applying || reuse.previewLoading || !memberCount || overLimit} onClick={reuse.apply}>
          {reuse.applying ? '최신 명단 확인 중…' : '회원 선택 교체'}
        </button>}
        {reuse.error && !reuse.applying && <button type="button" disabled={busy} onClick={reuse.sourceId ? () => reuse.selectSource(reuse.sourceId) : reuse.open}>다시 시도</button>}
        <button type="button" disabled={busy} onClick={reuse.close}>취소</button>
      </div>
    </div>}
  </section>;
}
