import { getSameGenderDoublesOnlyUnavailableReason } from '../shared/competitionCreateValidation.js';
import { MAX_COMPETITION_PARTICIPANTS } from './participantSelectionUtils.js';

export function getClubCompetitionReadiness({ members, selected, guests, skillTiers, form }) {
  const membersById = new Map(members.map(member => [member.id, member]));
  const selectedMembers = selected.map(id => membersById.get(id)).filter(Boolean);
  const participants = [...selectedMembers, ...guests];
  const participantCount = selected.length + guests.length;
  const maleCount = participants.filter(participant => participant.gender === 'MALE').length;
  const femaleCount = participants.filter(participant => participant.gender === 'FEMALE').length;
  const courtCount = Number(form.courtCount);
  const totalGames = Number(form.totalGames);
  const validCourtCount = Number.isInteger(courtCount) && courtCount >= 1 && courtCount <= 10;
  const validTotalGames = Number.isInteger(totalGames) && totalGames >= 1 && totalGames <= courtCount * 20;
  const minimumPlayers = validCourtCount ? courtCount * 4 : null;
  const missingPlayers = minimumPlayers == null ? null : Math.max(0, minimumPlayers - participantCount);
  const validTierIds = new Set(skillTiers.filter(tier => tier.id != null && tier.level != null).map(tier => String(tier.id)));
  const missingSkillNames = [
    ...selectedMembers.filter(member => !validTierIds.has(String(member.skillTierId)))
      .map(member => member.name),
    ...guests.flatMap((guest, index) => validTierIds.has(String(guest.skillTierId))
      ? [] : [guest.playerName.trim() || `게스트 ${index + 1}`]),
  ];
  const issues = [];

  if (!validCourtCount) issues.push('코트 수: 정수 1~10개');
  if (validCourtCount && !validTotalGames) issues.push(`전체 경기 수: 정수 1~${courtCount * 20}경기`);
  if (missingPlayers > 0) issues.push(`${missingPlayers}명 부족 · ${courtCount}코트 최소 ${minimumPlayers}명`);
  if (participantCount > MAX_COMPETITION_PARTICIPANTS) issues.push(`${participantCount - MAX_COMPETITION_PARTICIPANTS}명 제외 필요 · 최대 ${MAX_COMPETITION_PARTICIPANTS}명`);
  if (selectedMembers.length !== selected.length) issues.push('회원 명단을 새로고침해 주세요.');
  if (guests.some(guest => !guest.playerName.trim() || guest.playerName.trim().length > 9)) issues.push('게스트 이름을 1~9자로 입력해 주세요.');

  if (form.sameGenderDoublesOnly && participantCount > 0 && validTotalGames) {
    const reason = getSameGenderDoublesOnlyUnavailableReason({ maleCount, femaleCount, totalGames });
    if (reason) {
      const insufficientGender = (maleCount > 0 && maleCount < 4) || (femaleCount > 0 && femaleCount < 4);
      issues.push(insufficientGender ? '남복·여복: 참가하는 성별마다 최소 4명'
        : '남복·여복 배분 불가 · 인원 또는 경기 수 조정 필요');
    }
  }
  if (form.skillBalancedSchedule && missingSkillNames.length > 0) {
    const names = missingSkillNames.slice(0, 3).join(', ');
    const remaining = missingSkillNames.length > 3 ? ` 외 ${missingSkillNames.length - 3}명` : '';
    issues.push(`등급 미설정: ${names}${remaining}`);
  }

  return { participantCount, maleCount, femaleCount, courtCount, minimumPlayers, missingPlayers,
    missingSkillNames, issues, canSubmit: issues.length === 0 };
}
