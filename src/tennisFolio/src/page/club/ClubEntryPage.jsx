import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import ClubState from '../../components/club/ClubState';
import { isClubOperator } from '../../components/club/clubUtils';
import { getMyClubs } from '../../utils/clubApi';
import ClubAuthRequired from './ClubAuthRequired';
import { errorMessage, normalizeClub, unwrapData } from './clubPageUtils';
import { getLastSelectedClub } from './entry/lastSelectedClubStorage';
import '../Club.css';

function ClubEntryPage({ currentUser }) {
  if (!currentUser) return <ClubAuthRequired />;
  return <ClubEntry key={currentUser.userId} userId={currentUser.userId} />;
}

function ClubEntry({ userId }) {
  const navigate = useNavigate();
  const [status, setStatus] = useState('loading');
  const [error, setError] = useState('');
  const [retryVersion, setRetryVersion] = useState(0);

  useEffect(() => {
    let cancelled = false;
    setStatus('loading');
    setError('');

    getMyClubs()
      .then((response) => {
        if (cancelled) return;
        const clubs = unwrapData(response, []).map(normalizeClub).filter(isClubOperator);
        const lastSelectedClub = getLastSelectedClub(userId);
        const targetClub = clubs.find((club) => club.publicId === lastSelectedClub) ?? clubs[0];

        if (targetClub) {
          navigate(`/clubs/${targetClub.publicId}/dashboard`, { replace: true });
        } else {
          setStatus('empty');
        }
      })
      .catch((requestError) => {
        if (cancelled) return;
        setError(errorMessage(requestError, '운영 클럽을 불러오지 못했습니다.'));
        setStatus('error');
      });

    return () => { cancelled = true; };
  }, [navigate, retryVersion, userId]);

  return (
    <main className="club-mobile-page club-entry-page">
      {status === 'loading' && <p className="club-notice static" role="status">운영 클럽을 확인하고 있습니다.</p>}
      {status === 'error' && (
        <ClubState title="클럽을 불러올 수 없습니다" description={error}>
          <button className="club-button primary full" type="button" onClick={() => setRetryVersion((version) => version + 1)}>
            다시 시도
          </button>
        </ClubState>
      )}
      {status === 'empty' && (
        <ClubState title="아직 클럽이 없습니다" description="첫 클럽을 만들고 대진표와 회원을 관리해 보세요.">
          <button className="club-button primary full" type="button" onClick={() => navigate('/clubs/new')}>
            클럽 만들기
          </button>
        </ClubState>
      )}
    </main>
  );
}

export default ClubEntryPage;
