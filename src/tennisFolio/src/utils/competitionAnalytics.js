import { readAnalyticsStorage, trackEvent, writeAnalyticsStorage } from './analytics';

const recordedGames = new Set();
const usedCompetitions = new Set();

function hasRecordedScore(game) {
  return game?.status === 'COMPLETED' || [
    game?.score?.teamAScore,
    game?.score?.teamBScore,
    game?.score?.teamATiebreakScore,
    game?.score?.teamBTiebreakScore,
  ].some(value => Number(value ?? 0) > 0);
}

export function getCompetitionAnalyticsParams(competition) {
  return {
    public_id: competition?.publicId,
    competition_type: competition?.clubCompetition ? 'club' : 'general',
    mode: competition?.mode,
    total_players: Number(competition?.maleCount ?? 0) + Number(competition?.femaleCount ?? 0),
    court_count: competition?.courtCount,
    total_games: competition?.games?.length,
  };
}

export function trackCompetitionScoreSaved({ competition, game, scoreAction }) {
  if (!competition?.publicId || !game?.gameId) return;

  const previousGame = competition.games?.find(item => item.gameId === game.gameId);
  const updatedGames = (competition.games ?? []).map(item =>
    item.gameId === game.gameId ? game : item
  );
  const params = {
    ...getCompetitionAnalyticsParams(competition),
    game_id: game.gameId,
    round: game.round,
    court: game.court,
    score_action: scoreAction,
    is_first_record: !hasRecordedScore(previousGame) && hasRecordedScore(game),
    recorded_game_count: updatedGames.filter(hasRecordedScore).length,
    measurement_scope: 'browser_observed',
    team_a_score: game.score?.teamAScore ?? 0,
    team_b_score: game.score?.teamBScore ?? 0,
    team_a_tiebreak_score: game.score?.teamATiebreakScore ?? 0,
    team_b_tiebreak_score: game.score?.teamBTiebreakScore ?? 0,
    tiebreak_used: Number(game.score?.teamATiebreakScore ?? 0) > 0 ||
      Number(game.score?.teamBTiebreakScore ?? 0) > 0,
  };
  trackEvent('competition_score_saved', params);
  if (!hasRecordedScore(game)) return;

  const gameKey = `tf_score_recorded:${competition.publicId}:${game.gameId}`;
  if (!hasRecordedScore(previousGame) && !recordedGames.has(gameKey) &&
      readAnalyticsStorage('localStorage', gameKey) !== '1') {
    recordedGames.add(gameKey);
    writeAnalyticsStorage('localStorage', gameKey, '1');
    trackEvent('competition_score_entry_completed', params);
  }

  const usageKey = `tf_usage_started:${competition.publicId}`;
  if (!(competition.games ?? []).some(hasRecordedScore) && !usedCompetitions.has(usageKey) &&
      readAnalyticsStorage('localStorage', usageKey) !== '1') {
    usedCompetitions.add(usageKey);
    writeAnalyticsStorage('localStorage', usageKey, '1');
    trackEvent('competition_usage_started', params);
  }
}
