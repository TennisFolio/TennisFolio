const STORAGE_KEY_PREFIX = 'tennisfolio:lastSelectedClub:';

export function getLastSelectedClub(userId) {
  if (userId == null) return null;

  try {
    return window.localStorage.getItem(`${STORAGE_KEY_PREFIX}${userId}`);
  } catch {
    return null;
  }
}

export function rememberSelectedClub(userId, clubPublicId) {
  if (userId == null || !clubPublicId) return;

  try {
    window.localStorage.setItem(`${STORAGE_KEY_PREFIX}${userId}`, clubPublicId);
  } catch {
    // 저장소를 사용할 수 없어도 클럽 진입은 계속한다.
  }
}
