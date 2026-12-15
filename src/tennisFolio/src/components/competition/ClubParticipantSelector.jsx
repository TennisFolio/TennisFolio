export default function ClubParticipantSelector({ members, selected, onToggle, guests, onGuestChange, onAddGuest, onRemoveGuest, skillTiers }) {
  return <section className="competition-panel club-competition-roster">
    <div className="competition-section-heading"><div><h2>참가자 선택</h2><p>클럽원의 이름·성별·실력은 등록 정보를 사용합니다.</p></div></div>
    <div className="club-competition-member-grid">
      {members.map(member => <label key={member.id}>
        <input type="checkbox" checked={selected.includes(member.id)} onChange={() => onToggle(member.id)} />
        <span><strong>{member.name}</strong><small>{member.gender === 'MALE' ? '남' : '여'} · {member.skillTierName ?? '등급 미정'}</small></span>
      </label>)}
      {!members.length && <p>선택할 수 있는 활성 클럽원이 없습니다.</p>}
    </div>
    <h3>게스트</h3>
    {guests.map((guest, index) => <div className="club-competition-guest" key={guest.key}>
      <input aria-label={`게스트 ${index + 1} 이름`} placeholder="이름 (최대 9자)" maxLength={9} required value={guest.playerName} onChange={e => onGuestChange(guest.key, 'playerName', e.target.value)} />
      <select aria-label={`게스트 ${index + 1} 성별`} value={guest.gender} onChange={e => onGuestChange(guest.key, 'gender', e.target.value)}><option value="MALE">남</option><option value="FEMALE">여</option></select>
      <select aria-label={`게스트 ${index + 1} 실력`} value={guest.skillTierId} onChange={e => onGuestChange(guest.key, 'skillTierId', e.target.value)}>
        <option value="">등급 미정</option>{skillTiers.map(tier => <option key={tier.id} value={tier.id}>{tier.name}</option>)}
      </select>
      <button className="club-competition-guest-remove" type="button" aria-label={`게스트 ${index + 1} 삭제`} onClick={() => onRemoveGuest(guest.key)}>삭제</button>
    </div>)}
    <button type="button" onClick={onAddGuest}>게스트 추가</button>
    <p className="club-competition-selection-count" role="status">총 <strong>{selected.length + guests.length}명</strong> 선택</p>
  </section>;
}
