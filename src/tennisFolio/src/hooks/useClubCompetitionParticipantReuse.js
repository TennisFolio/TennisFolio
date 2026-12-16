import { useEffect, useRef, useState } from 'react';
import { getClubReuseCandidates, getClubMembers, getClubReusableParticipants } from '../utils/clubApi';
import { unwrapData, errorMessage } from '../page/club/clubPageUtils';
import { MAX_COMPETITION_PARTICIPANTS, normalizeActiveMemberIds } from '../components/competition/club-create/participantSelectionUtils';

export default function useClubCompetitionParticipantReuse({ clubPublicId, guestCount, onApply }) {
  const requestVersion = useRef(0);
  const listVersion = useRef(0);
  const listInFlight = useRef(false);
  const [isOpen, setIsOpen] = useState(false);
  const [competitions, setCompetitions] = useState([]);
  const [sourceId, setSourceId] = useState('');
  const [preview, setPreview] = useState(null);
  const [loading, setLoading] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);
  const [hasNext, setHasNext] = useState(false);
  const [page, setPage] = useState(-1);
  const [listError, setListError] = useState('');
  const [previewLoading, setPreviewLoading] = useState(false);
  const [applying, setApplying] = useState(false);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  useEffect(() => () => {
    requestVersion.current += 1;
    listVersion.current += 1;
  }, [clubPublicId]);

  const close = () => {
    requestVersion.current += 1;
    listVersion.current += 1;
    listInFlight.current = false;
    setIsOpen(false);
    setLoading(false);
    setLoadingMore(false);
    setPreviewLoading(false);
    setApplying(false);
    setError('');
  };

  const open = async () => {
    requestVersion.current += 1;
    const version = ++listVersion.current;
    listInFlight.current = true;
    setIsOpen(true);
    setLoading(true);
    setLoadingMore(false);
    setHasNext(false);
    setPage(-1);
    setListError('');
    setPreviewLoading(false);
    setApplying(false);
    setCompetitions([]);
    setSourceId('');
    setPreview(null);
    setError('');
    setFeedback('');
    try {
      const response = await getClubReuseCandidates(clubPublicId, 0);
      if (version !== listVersion.current) return;
      const data = unwrapData(response, null);
      if (!data) throw new Error('대진표 목록을 확인하지 못했습니다.');
      setCompetitions(data.competitions);
      setHasNext(data.hasNext);
      setPage(data.page);
    } catch (ex) {
      if (version === listVersion.current) setListError(errorMessage(ex, '이전 대진표 목록을 불러오지 못했습니다.'));
    } finally {
      if (version === listVersion.current) {
        listInFlight.current = false;
        setLoading(false);
      }
    }
  };

  const loadMore = async () => {
    if (!hasNext || listInFlight.current || !isOpen) return;
    const version = ++listVersion.current;
    listInFlight.current = true;
    setLoadingMore(true);
    setListError('');
    try {
      const response = await getClubReuseCandidates(clubPublicId, page + 1);
      if (version !== listVersion.current) return;
      const data = unwrapData(response, null);
      if (!data) throw new Error('대진표 목록을 확인하지 못했습니다.');
      setCompetitions(rows => [...new Map([...rows, ...data.competitions].map(row => [row.publicId, row])).values()]);
      setHasNext(data.hasNext);
      setPage(data.page);
    } catch (ex) {
      if (version === listVersion.current) setListError(errorMessage(ex, '이전 대진표를 더 불러오지 못했습니다. 다시 시도해 주세요.'));
    } finally {
      if (version === listVersion.current) {
        listInFlight.current = false;
        setLoadingMore(false);
      }
    }
  };

  const selectSource = async (id) => {
    const version = ++requestVersion.current;
    setSourceId(id);
    setPreview(null);
    setError('');
    setPreviewLoading(Boolean(id));
    if (!id) return;
    try {
      const response = await getClubReusableParticipants(clubPublicId, id);
      if (version !== requestVersion.current) return;
      setPreview(unwrapData(response, null));
    } catch (ex) {
      if (version === requestVersion.current) setError(errorMessage(ex, '참가자 명단을 불러오지 못했습니다. 다른 대진표를 선택하거나 다시 시도해 주세요.'));
    } finally {
      if (version === requestVersion.current) setPreviewLoading(false);
    }
  };

  const apply = async () => {
    if (!preview || applying || previewLoading) return;
    const version = ++requestVersion.current;
    setApplying(true);
    setError('');
    try {
      const [memberResponse, sourceResponse] = await Promise.all([
        getClubMembers(clubPublicId), getClubReusableParticipants(clubPublicId, sourceId),
      ]);
      if (version !== requestVersion.current) return;
      const currentMembers = unwrapData(memberResponse, []);
      const currentPreview = unwrapData(sourceResponse, null);
      if (!currentPreview) throw new Error('참가자 명단을 확인하지 못했습니다. 다시 시도해 주세요.');
      const memberIds = normalizeActiveMemberIds(currentPreview.memberIds, currentMembers);
      setPreview({ ...currentPreview, memberIds });
      if (!memberIds.length) {
        setError('현재 불러올 수 있는 활성 회원이 없습니다. 기존 선택은 유지됩니다.');
        return;
      }
      if (memberIds.length + guestCount > MAX_COMPETITION_PARTICIPANTS) {
        setError(`게스트를 포함하면 ${memberIds.length + guestCount}명입니다. 최대 40명에 맞게 게스트를 줄이거나 취소 후 직접 선택해 주세요.`);
        return;
      }
      onApply(currentMembers, memberIds);
      listVersion.current += 1;
      listInFlight.current = false;
      setLoadingMore(false);
      setFeedback(`클럽원 ${memberIds.length}명을 불러왔습니다. 게스트와 경기 설정은 유지했습니다.`);
      setIsOpen(false);
    } catch (ex) {
      if (version === requestVersion.current) setError(errorMessage(ex, ex.message || '최신 명단을 확인하지 못했습니다. 기존 선택은 유지됩니다.'));
    } finally {
      if (version === requestVersion.current) setApplying(false);
    }
  };

  return { isOpen, competitions, sourceId, preview, loading, loadingMore, hasNext, listError, previewLoading, applying, error, feedback, open, close, selectSource, apply, loadMore };
}
