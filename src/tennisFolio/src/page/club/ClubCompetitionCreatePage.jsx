import { useEffect, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import ClubDashboardLayout from '../../components/club/dashboard/ClubDashboardLayout';
import { getClub, getClubMembers } from '../../utils/clubApi';
import { apiRequestSilent } from '../../utils/apiClient';
import { unwrapData, errorMessage } from './clubPageUtils';
import ClubAuthRequired from './ClubAuthRequired';
import ClubParticipantSelector from '../../components/competition/ClubParticipantSelector';
import PreviousCompetitionParticipantsPanel from '../../components/competition/club-create/PreviousCompetitionParticipantsPanel';
import ClubCompetitionReadiness from '../../components/competition/club-create/ClubCompetitionReadiness.jsx';
import { getClubCompetitionReadiness } from '../../components/competition/club-create/clubCompetitionReadinessUtils.js';
import { getCompetitionCreateErrorMessage } from '../../components/competition/shared/competitionCreateValidation';
import useClubCompetitionParticipantReuse from '../../hooks/useClubCompetitionParticipantReuse';
import { incrementSessionCompetitionCreateCount, trackEvent } from '../../utils/analytics';
import { filterMembersByName, selectMemberIds, deselectMemberIds } from '../../components/competition/club-create/participantSelectionUtils';
import '../Competition.css';
import '../Club.css';
import './ClubCompetitionCreatePage.css';

const initialDate = () => {
  const date = new Date();
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16);
};

export default function ClubCompetitionCreatePage({ currentUser }) {
  const { clubPublicId } = useParams();
  if (!currentUser) return <ClubAuthRequired />;
  return <ClubDashboardLayout clubPublicId={clubPublicId} currentUser={currentUser} activeMenu="competition-create">
    <ClubCompetitionCreateForm key={`${clubPublicId}:${currentUser.userId}`} currentUser={currentUser} />
  </ClubDashboardLayout>;
}

function ClubCompetitionCreateForm({ currentUser }) {
  const { clubPublicId } = useParams();
  const navigate = useNavigate();
  const [club, setClub] = useState(null);
  const [members, setMembers] = useState([]);
  const [selected, setSelected] = useState([]);
  const [memberKeyword, setMemberKeyword] = useState('');
  const [guests, setGuests] = useState([]);
  const [form, setForm] = useState({ competitionName: '클럽 대진표', startAt: initialDate(), courtCount: 1, totalGames: 6, sameGenderDoublesOnly: false, skillBalancedSchedule: false });
  const [error, setError] = useState('');
  const [loadError, setLoadError] = useState('');
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const reuse = useClubCompetitionParticipantReuse({
    clubPublicId,
    guestCount: guests.length,
    onApply: (currentMembers, memberIds) => {
      setMembers(currentMembers);
      setSelected(memberIds);
      setError('');
    },
  });
  useEffect(() => {
    if (!club) return;
    trackEvent('competition_create_funnel_step', {
      competition_type: 'club',
      funnel_step: 'create_form_view',
      mode: 'FIXED_SCHEDULE',
    });
  }, [club]);
  useEffect(() => {
    if (!currentUser) return;
    let cancelled = false;
    setLoading(true);
    setLoadError('');
    Promise.all([getClub(clubPublicId), getClubMembers(clubPublicId)])
      .then(([clubResponse, memberResponse]) => {
        if (cancelled) return;
        setClub(unwrapData(clubResponse, null));
        setMembers(unwrapData(memberResponse, []));
      }).catch(ex => { if (!cancelled) setLoadError(errorMessage(ex, '클럽 정보를 불러오지 못했습니다.')); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [clubPublicId, currentUser]);

  const visibleMembers = filterMembersByName(members, memberKeyword);
  const visibleMemberIds = visibleMembers.map(member => member.id);
  const readiness = getClubCompetitionReadiness({ members, selected, guests, skillTiers: club?.skillTiers ?? [], form });
  const change = (name, value) => {
    setForm(previous => ({ ...previous, [name]: value }));
    setError('');
  };
  const changeSelection = update => {
    setSelected(update);
    setError('');
  };
  const changeGuests = update => {
    setGuests(update);
    setError('');
  };
  const submit = async event => {
    event.preventDefault();
    if (busy || reuse.applying) return;
    const analyticsPayload = {
      competition_type: 'club',
      mode: 'FIXED_SCHEDULE',
      total_players: selected.length + guests.length,
      member_count: selected.length,
      guest_count: guests.length,
      court_count: Number(form.courtCount),
      total_games: Number(form.totalGames),
      same_gender_doubles_only: form.sameGenderDoublesOnly,
      skill_balanced_schedule: form.skillBalancedSchedule,
    };
    trackEvent('competition_create_attempt', analyticsPayload);
    trackEvent('competition_create_funnel_step', { ...analyticsPayload, funnel_step: 'submit' });
    if (!readiness.canSubmit) {
      trackEvent('competition_create_failure', { ...analyticsPayload, failure_type: 'validation' });
      setError(readiness.issues[0]); return;
    }
    const participants = [
      ...selected.map(clubMemberId => ({ clubMemberId })),
      ...guests.map(({ playerName, gender, skillTierId }) => ({ playerName: playerName.trim(), gender, skillTierId: skillTierId ? Number(skillTierId) : null })),
    ];
    setBusy(true); setError('');
    try {
      const response = await apiRequestSilent.post('/api/competitions', { ...form, mode: 'FIXED_SCHEDULE', clubPublicId, courtCount: Number(form.courtCount), totalGames: Number(form.totalGames), participants });
      const created = unwrapData(response, null);
      if (!created?.publicId) throw new Error('대진표를 만들지 못했습니다.');
      trackEvent('competition_create_success', {
        ...analyticsPayload,
        public_id: created.publicId,
        session_competition_create_count: incrementSessionCompetitionCreateCount(),
      });
      trackEvent('competition_create_funnel_step', {
        ...analyticsPayload, public_id: created.publicId, funnel_step: 'created',
      });
      navigate(`/competitions/${created.publicId}?view=manage`);
    } catch (ex) {
      trackEvent('competition_create_failure', {
        ...analyticsPayload,
        failure_type: 'network_or_server',
        status_code: ex.response?.status,
      });
      setError(getCompetitionCreateErrorMessage(ex));
    }
    finally { setBusy(false); }
  };
  return <section className="club-competition-create club-dashboard-competition-create">
    <header className="club-dashboard-heading">
      <div>
        <h1>대진표 만들기</h1>
        <p>{club?.name ?? '클럽'}의 참가자를 선택하고 경기 일정을 정해 주세요.</p>
      </div>
    </header>
    {loadError && <p className="competition-message error" role="alert">{loadError}</p>}
    {loading ? <p className="club-competition-loading" role="status">불러오는 중입니다.</p> : club && <form onSubmit={submit} aria-busy={busy}>
      <div className="club-competition-inputs">
        <section className="competition-panel club-competition-settings">
          <div className="competition-section-heading"><h2>경기 설정</h2></div>
          <div className="club-competition-fields">
            <label className="club-competition-field">이름<input required maxLength={50} value={form.competitionName} onChange={e => change('competitionName', e.target.value)} /></label>
            <label className="club-competition-field">운영 일시<input type="datetime-local" required value={form.startAt} onChange={e => change('startAt', e.target.value)} /></label>
            <label className="club-competition-field">코트 수<input type="number" min="1" max="10" required value={form.courtCount} onChange={e => change('courtCount', e.target.value)} /></label>
            <label className="club-competition-field">전체 경기 수<input type="number" min="1" max={Number(form.courtCount) * 20} required value={form.totalGames} onChange={e => change('totalGames', e.target.value)} /></label>
          </div>
          <div className="club-competition-options">
            <label className="club-competition-option"><input type="checkbox" checked={form.sameGenderDoublesOnly} onChange={e => change('sameGenderDoublesOnly', e.target.checked)} /><span>남복·여복만 생성<small>남자 4명 또는 여자 4명으로만 경기를 구성해요.</small></span></label>
            <label className="club-competition-option"><input type="checkbox" checked={form.skillBalancedSchedule} onChange={e => change('skillBalancedSchedule', e.target.checked)} /><span>실력 기반 대진<small>모든 참가자의 실력 등급이 필요해요.</small></span></label>
          </div>
        </section>
        <PreviousCompetitionParticipantsPanel reuse={reuse} selectedCount={selected.length} guestCount={guests.length} busy={busy} />
        <ClubParticipantSelector members={members} selected={selected} onToggle={id => changeSelection(ids => ids.includes(id) ? ids.filter(value => value !== id) : [...ids, id])}
          visibleMembers={visibleMembers} keyword={memberKeyword} onKeywordChange={setMemberKeyword} busy={busy || reuse.applying}
          onSelectVisible={() => changeSelection(ids => selectMemberIds(ids, visibleMemberIds))}
          onDeselectVisible={() => changeSelection(ids => deselectMemberIds(ids, visibleMemberIds))}
          guests={guests} skillTiers={club.skillTiers ?? []}
          onAddGuest={() => changeGuests(rows => [...rows, { key: crypto.randomUUID(), playerName: '', gender: 'MALE', skillTierId: '' }])}
          onRemoveGuest={key => changeGuests(rows => rows.filter(row => row.key !== key))}
          onGuestChange={(key, name, value) => changeGuests(rows => rows.map(row => row.key === key ? { ...row, [name]: value } : row))} />
      </div>
      <div className="club-competition-review">
        <ClubCompetitionReadiness readiness={readiness} />
        {error && <p id="club-competition-submit-error" className="competition-message error" role="alert">{error}</p>}
        <button className="club-competition-submit" type="submit" disabled={busy || reuse.applying} aria-describedby={error ? 'club-competition-readiness club-competition-submit-error' : 'club-competition-readiness'}>{busy ? '생성 중…' : '대진표 생성'}</button>
      </div>
    </form>}
  </section>;
}
