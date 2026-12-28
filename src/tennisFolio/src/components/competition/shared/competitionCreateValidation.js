export function isSameGenderDoublesOnlyUnavailable(maleCount, femaleCount) {
  return [maleCount, femaleCount].some(count => count > 0 && count < 4);
}

export function canAllocateSameGenderDoublesOnlyGames(maleCount, femaleCount, totalGames) {
  const playerCount = maleCount + femaleCount;
  if (playerCount <= 0 || totalGames <= 0) return false;

  const totalSlots = totalGames * 4;
  const minGames = Math.floor(totalSlots / playerCount);
  const extraSlots = totalSlots - playerCount * minGames;
  const minMaleExtraSlots = Math.max(0, extraSlots - femaleCount);
  const maxMaleExtraSlots = Math.min(maleCount, extraSlots);

  for (let maleExtraSlots = minMaleExtraSlots; maleExtraSlots <= maxMaleExtraSlots; maleExtraSlots += 1) {
    const femaleExtraSlots = extraSlots - maleExtraSlots;
    const maleSlots = maleCount * minGames + maleExtraSlots;
    const femaleSlots = femaleCount * minGames + femaleExtraSlots;
    const maleGames = maleSlots / 4;
    const femaleGames = femaleSlots / 4;
    if (maleSlots % 4 === 0 && femaleSlots % 4 === 0
      && maleGames + femaleGames === totalGames
      && (maleGames === 0 || maleCount >= 4)
      && (femaleGames === 0 || femaleCount >= 4)) return true;
  }
  return false;
}

export function getSameGenderDoublesOnlyUnavailableReason({ maleCount, femaleCount, totalGames }) {
  if (isSameGenderDoublesOnlyUnavailable(maleCount, femaleCount)) {
    return `남복·여복만 생성하려면 참가하는 성별마다 4명 이상이 필요해요. 현재 남자 ${maleCount}명, 여자 ${femaleCount}명입니다. 인원을 조정하거나 옵션을 꺼 주세요.`;
  }
  if (!canAllocateSameGenderDoublesOnlyGames(maleCount, femaleCount, totalGames)) {
    return '남복/여복만으로는 현재 인원과 총 경기 수를 공정하게 배분할 수 없어요.';
  }
  return '';
}

export function getCompetitionCreateErrorMessage(error) {
  const serverMessage = error?.response?.data?.message;
  const message = typeof serverMessage === 'string' ? serverMessage : '';
  if (/[가-힣]/.test(message)) return message;

  // 이전 서버 버전과 연결돼도 내부 옵션 이름을 사용자에게 노출하지 않는다.
  if (message?.includes('sameGenderDoublesOnly requires')) {
    return '남복·여복만 생성하려면 참가하는 성별마다 4명 이상이 필요해요. 인원을 조정하거나 옵션을 꺼 주세요.';
  }
  if (message?.includes('sameGenderDoublesOnly cannot allocate')) {
    return '남복·여복만으로는 현재 인원과 전체 경기 수를 고르게 배분할 수 없어요. 전체 경기 수를 바꾸거나 옵션을 꺼 주세요.';
  }
  if (error?.response?.status === 401) return '로그인 후 다시 대진표를 만들어 주세요.';
  if (error?.response?.status === 403) return '클럽 운영진 계정으로 대진표를 만들어 주세요.';
  if (error?.response?.status === 400) return '참가 인원과 코트 수, 전체 경기 수를 확인한 뒤 다시 만들어 주세요.';
  return '대진표를 만들지 못했어요. 잠시 후 다시 시도해 주세요.';
}
