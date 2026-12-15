import { useEffect, useMemo, useState } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import ClubDetailView from '../../components/club/ClubDetailView';
import ClubMessage from '../../components/club/ClubMessage';
import ClubState from '../../components/club/ClubState';
import { isClubOperator, sortClubMembers } from '../../components/club/clubUtils';
import { getClub, getClubCompetitions, getClubMembers } from '../../utils/clubApi';
import { apiRequestSilent } from '../../utils/apiClient';
import ClubAuthRequired from './ClubAuthRequired';
import { errorMessage, normalizeClub, unwrapData } from './clubPageUtils';
import '../Club.css';


function currentMonthValue() {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
}

function shiftMonth(monthValue, delta) {
  const [year, month] = monthValue.split('-').map(Number);
  const date = new Date(year, month - 1 + delta, 1);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`;
}

function ClubDetailPage({ currentUser }) {
  const navigate = useNavigate();
  const location = useLocation();
  const { publicId } = useParams();
  const [activeTab, setActiveTab] = useState(location.state?.activeTab ?? 'competitions');
  const [selectedClub, setSelectedClub] = useState(null);
  const [members, setMembers] = useState([]);
  const [competitions, setCompetitions] = useState([]);
  const [selectedCompetitionMonth, setSelectedCompetitionMonth] = useState(currentMonthValue);
  const [memberQuery, setMemberQuery] = useState('');
  const [error, setError] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [isMembersLoading, setIsMembersLoading] = useState(false);
  const [isCompetitionsLoading, setIsCompetitionsLoading] = useState(false);

  const isAdmin = isClubOperator(selectedClub);
  const sortedMembers = useMemo(() => sortClubMembers(members), [members]);
  const visibleCompetitions = useMemo(
    () => competitions.filter((competition) => competition.startAt?.slice(0, 7) === selectedCompetitionMonth),
    [competitions, selectedCompetitionMonth],
  );

  useEffect(() => {
    if (!currentUser || !publicId) {
      return;
    }

    let cancelled = false;
    setIsLoading(true);
    setError('');
    setSelectedClub(null);
    setMembers([]);
    setCompetitions([]);

    getClub(publicId)
      .then((response) => {
        if (!cancelled) {
          setSelectedClub(normalizeClub(unwrapData(response, null)));
        }
      })
      .catch((requestError) => {
        if (!cancelled) {
          setError(errorMessage(requestError, '클럽 정보를 불러오지 못했습니다.'));
        }
      })
      .finally(() => {
        if (!cancelled) {
          setIsLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [currentUser, publicId]);

  useEffect(() => {
    if (!currentUser || !publicId) {
      return undefined;
    }

    const timeoutId = window.setTimeout(() => {
      setIsMembersLoading(true);
      getClubMembers(publicId, memberQuery.trim())
        .then((response) => setMembers(unwrapData(response, [])))
        .catch((requestError) => {
          setError(errorMessage(requestError, '클럽원 목록을 불러오지 못했습니다.'));
        })
        .finally(() => setIsMembersLoading(false));
    }, 250);

    return () => window.clearTimeout(timeoutId);
  }, [currentUser, publicId, memberQuery]);

  useEffect(() => {
    if (!currentUser || !publicId || activeTab !== 'competitions') {
      return;
    }

    setIsCompetitionsLoading(true);
    getClubCompetitions(publicId)
      .then((response) => setCompetitions(unwrapData(response, [])))
      .catch((requestError) => {
        setError(errorMessage(requestError, '대진표 목록을 불러오지 못했습니다.'));
      })
      .finally(() => setIsCompetitionsLoading(false));
  }, [activeTab, currentUser, publicId]);

  if (!currentUser) {
    return <ClubAuthRequired />;
  }

  return (
    <main className="club-mobile-page">
      {isLoading && <p className="club-notice static">클럽 정보를 불러오는 중입니다.</p>}
      {!isLoading && !selectedClub && (
        <ClubState eyebrow="CLUB" title="클럽을 찾을 수 없습니다">
          <ClubMessage error={error} />
          <button
            className="club-button full"
            type="button"
            onClick={() => navigate('/clubs')}
          >
            클럽 목록
          </button>
        </ClubState>
      )}
      {selectedClub && (
        <>
          <ClubMessage error={error} />
          <ClubDetailView
            club={selectedClub}
            isAdmin={isAdmin}
            activeTab={activeTab}
            members={members}
            sortedMembers={sortedMembers}
            competitions={competitions}
            visibleCompetitions={visibleCompetitions}
            selectedCompetitionMonth={selectedCompetitionMonth}
            memberQuery={memberQuery}
            isMembersLoading={isMembersLoading}
            isCompetitionsLoading={isCompetitionsLoading}
            onChangeTab={setActiveTab}
            onPreviousCompetitionMonth={() =>
              setSelectedCompetitionMonth((monthValue) => shiftMonth(monthValue, -1))
            }
            onNextCompetitionMonth={() =>
              setSelectedCompetitionMonth((monthValue) => shiftMonth(monthValue, 1))
            }
            onChangeMemberQuery={setMemberQuery}
            onEditClub={() => navigate(`/clubs/${selectedClub.publicId}/edit`)}
            onOpenDashboard={() =>
              navigate(`/clubs/${selectedClub.publicId}/dashboard`)
            }
            onAddCompetition={() =>
              navigate(`/clubs/${selectedClub.publicId}/competitions/new`)
            }
            onDeleteCompetition={async (competition) => {
              if (!window.confirm(`“${competition.name}” 대진표를 삭제하시겠습니까?`)) return;
              try {
                await apiRequestSilent.delete(`/api/competitions/${competition.publicId}`);
                setCompetitions(rows => rows.filter(row => row.publicId !== competition.publicId));
              } catch (requestError) {
                setError(errorMessage(requestError, '대진표를 삭제하지 못했습니다.'));
              }
            }}
            onOpenCompetition={(competition) =>
              navigate(
                `/competitions/${competition.publicId}`,
              )
            }
            onOpenMemberManagement={() =>
              navigate(`/clubs/${selectedClub.publicId}/dashboard/members`)
            }
            onBackToClubs={() => navigate('/clubs')}
          />
        </>
      )}
    </main>
  );
}

export default ClubDetailPage;
