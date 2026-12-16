export const MAX_COMPETITION_PARTICIPANTS = 40;

export function filterMembersByName(members, keyword) {
  const normalizedKeyword = keyword.trim().toLowerCase();
  return members.filter(member => member.name.toLowerCase().includes(normalizedKeyword));
}

export function selectMemberIds(selected, memberIds) {
  return [...new Set([...selected, ...memberIds])];
}

export function deselectMemberIds(selected, memberIds) {
  const removedIds = new Set(memberIds);
  return selected.filter(id => !removedIds.has(id));
}
