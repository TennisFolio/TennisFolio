import { MAX_COMPETITION_PARTICIPANTS } from './club-create/participantSelectionUtils';

export default function ClubParticipantSelector({ members, visibleMembers, keyword, onKeywordChange, selected, onToggle, onSelectVisible, onDeselectVisible, guests, onGuestChange, onAddGuest, onRemoveGuest, skillTiers, busy = false }) {
  const isSearching = keyword.trim().length > 0;
  const visibleSelectedCount = visibleMembers.filter(member => selected.includes(member.id)).length;
  const participantCount = selected.length + guests.length;

  return <section className="competition-panel club-competition-roster">
    <div className="competition-section-heading"><div><h2>참가자 선택</h2><p>클럽원의 이름·성별·실력은 등록 정보를 사용합니다.</p></div></div>
    <div className="club-competition-member-search">
      <label htmlFor="club-competition-member-keyword">클럽원 이름 검색</label>
      <div className="club-competition-search-controls">
        <input id="club-competition-member-keyword" type="search" placeholder="이름으로 검색" value={keyword}
          disabled={busy} aria-controls="club-competition-member-list"
          onChange={event => onKeywordChange(event.target.value)}
          onKeyDown={event => { if (event.key === 'Enter') event.preventDefault(); }} />
        {keyword && <button className="club-competition-search-clear" type="button" aria-label="검색어 지우기" title="검색어 지우기" disabled={busy} onClick={() => onKeywordChange('')}>×</button>}
      </div>
    </div>
    <div className="club-competition-selection-toolbar">
      <p role="status">전체 {members.length}명 중 {visibleMembers.length}명 표시</p>
      <div className="club-competition-selection-actions">
        <button type="button" disabled={busy || !visibleMembers.length || visibleSelectedCount === visibleMembers.length} onClick={onSelectVisible}>
          {isSearching ? '검색 결과 선택' : '전체 선택'}
        </button>
        <button type="button" disabled={busy || !visibleSelectedCount} onClick={onDeselectVisible}>
          {isSearching ? '검색 결과 해제' : '전체 해제'}
        </button>
      </div>
    </div>
    {isSearching && <p className="club-competition-search-hint">검색 결과 밖의 선택과 게스트는 유지됩니다.</p>}
    <div className="club-competition-member-grid" id="club-competition-member-list">
      {visibleMembers.map(member => <label key={member.id}>
        <input type="checkbox" disabled={busy} checked={selected.includes(member.id)} onChange={() => onToggle(member.id)} />
        <span><strong>{member.name}</strong><small>{member.gender === 'MALE' ? '남' : '여'} · {member.skillTierName ?? '등급 미정'}</small></span>
      </label>)}
    </div>
    {!members.length ? <p className="club-competition-empty">선택할 수 있는 활성 클럽원이 없습니다.</p>
      : !visibleMembers.length && <p className="club-competition-empty">검색 결과가 없습니다. 다른 이름을 입력하거나 검색어를 지워 주세요.</p>}
    <div className="club-competition-guest-heading">
      <h3>게스트 <span>{guests.length}명</span></h3>
      <button className="club-competition-guest-add" type="button" disabled={busy} onClick={onAddGuest}>+ 게스트 추가</button>
    </div>
    {!guests.length && <p className="club-competition-guest-hint">클럽원으로 등록하지 않고 이번 대진표에만 추가할 수 있어요.</p>}
    {guests.map((guest, index) => <div className="club-competition-guest" key={guest.key}>
      <input disabled={busy} aria-label={`게스트 ${index + 1} 이름`} placeholder="이름 (최대 9자)" maxLength={9} required value={guest.playerName} onChange={e => onGuestChange(guest.key, 'playerName', e.target.value)} />
      <select disabled={busy} aria-label={`게스트 ${index + 1} 성별`} value={guest.gender} onChange={e => onGuestChange(guest.key, 'gender', e.target.value)}><option value="MALE">남</option><option value="FEMALE">여</option></select>
      <select disabled={busy} aria-label={`게스트 ${index + 1} 실력`} value={guest.skillTierId} onChange={e => onGuestChange(guest.key, 'skillTierId', e.target.value)}>
        <option value="">등급 미정</option>{skillTiers.map(tier => <option key={tier.id} value={tier.id}>{tier.name}</option>)}
      </select>
      <button disabled={busy} className="club-competition-guest-remove" type="button" aria-label={`게스트 ${index + 1} 삭제`} title="게스트 삭제" onClick={() => onRemoveGuest(guest.key)}>×</button>
    </div>)}
    <p className="club-competition-selection-count" role="status">총 <strong>{participantCount}명</strong> 선택 (클럽원 {selected.length}명 · 게스트 {guests.length}명)</p>
    {participantCount > MAX_COMPETITION_PARTICIPANTS && <p className="club-competition-selection-warning" role="alert">
      참가자는 최대 {MAX_COMPETITION_PARTICIPANTS}명입니다. 현재 {participantCount}명으로, {participantCount - MAX_COMPETITION_PARTICIPANTS}명을 제외해 주세요.
    </p>}
  </section>;
}
