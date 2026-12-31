import { useCallback, useEffect, useState } from 'react';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import DashboardKpiCards from '../../components/club/dashboard/DashboardKpiCards';
import DashboardStatisticsNote from '../../components/club/dashboard/DashboardStatisticsNote';
import MemberParticipationPanel from '../../components/club/dashboard/MemberParticipationPanel';
import MonthlyCompetitionsPanel from '../../components/club/dashboard/MonthlyCompetitionsPanel';
import ClubDashboardLayout from '../../components/club/dashboard/ClubDashboardLayout';
import ClubState from '../../components/club/ClubState';
import { getClubDashboard } from '../../utils/clubApi';
import ClubAuthRequired from './ClubAuthRequired';
import { errorMessage, unwrapData } from './clubPageUtils';
import '../Club.css';

function currentMonthValue() {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
}

function parseMonthValue(value) {
  if (!/^\d{4}-(0[1-9]|1[0-2])$/.test(value ?? '')) {
    return null;
  }

  const [year, month] = value.split('-').map(Number);
  return { year, month, value };
}

function shiftMonth({ year, month }, delta) {
  const date = new Date(year, month - 1 + delta, 1);
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}`;
}

function ClubDashboardPage({ currentUser }) {
  const navigate = useNavigate();
  const { clubPublicId } = useParams();
  const [searchParams, setSearchParams] = useSearchParams();
  const [dashboard, setDashboard] = useState(null);
  const [error, setError] = useState('');
  const [isLoading, setIsLoading] = useState(true);
  const [memberFilter, setMemberFilter] = useState('all');
  const [memberPage, setMemberPage] = useState(0);
  const requestedMonth = parseMonthValue(searchParams.get('month'));
  const requestedYear = requestedMonth?.year;
  const requestedMonthNumber = requestedMonth?.month;
  const selectedMonth = requestedMonth ?? parseMonthValue(currentMonthValue());
  const isFutureMonth = selectedMonth.value > currentMonthValue();

  const loadDashboard = useCallback(() => {
    if (!currentUser || !clubPublicId) {
      return () => {};
    }

    let cancelled = false;
    setIsLoading(true);
    setError('');

    getClubDashboard(clubPublicId, {
      year: requestedYear,
      month: requestedMonthNumber,
      memberFilter,
      page: memberPage,
    })
      .then((response) => {
        if (!cancelled) {
          const nextDashboard = unwrapData(response, null);
          setDashboard(nextDashboard);
          if (!requestedYear && nextDashboard?.period && nextDashboard.hasCompetitionHistory !== false) {
            setSearchParams((currentParams) => {
              if (currentParams.has('month')) {
                return currentParams;
              }
              const nextParams = new URLSearchParams(currentParams);
              nextParams.set(
                'month',
                `${nextDashboard.period.year}-${String(nextDashboard.period.month).padStart(2, '0')}`,
              );
              return nextParams;
            }, { replace: true });
          }
        }
      })
      .catch((requestError) => {
        if (!cancelled) {
          setError(errorMessage(requestError, '대시보드 정보를 불러오지 못했습니다.'));
          setDashboard(null);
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
  }, [clubPublicId, currentUser, memberFilter, memberPage, requestedMonthNumber, requestedYear, setSearchParams]);

  useEffect(() => loadDashboard(), [loadDashboard]);

  if (!currentUser) {
    return <ClubAuthRequired />;
  }

  const changeMonth = (delta) => {
    setMemberFilter('all');
    setMemberPage(0);
    setSearchParams({ month: shiftMonth(selectedMonth, delta) });
  };

  const changeMemberFilter = (filter) => {
    if (filter !== memberFilter) {
      setMemberFilter(filter);
      setMemberPage(0);
    }
  };

  return (
    <ClubDashboardLayout clubPublicId={clubPublicId} currentUser={currentUser} activeMenu="dashboard">
        {isLoading ? (
          <p className="club-notice static">대시보드를 불러오는 중입니다.</p>
        ) : !dashboard ? (
          <div className="club-dashboard-error-state">
            <ClubState
              eyebrow="CLUB"
              title="대시보드를 불러올 수 없습니다"
              description={error || '잠시 후 다시 시도해 주세요.'}
            >
              <div className="club-dashboard-error-actions">
                <button className="club-button primary" type="button" onClick={loadDashboard}>
                  다시 시도
                </button>
                <button className="club-button" type="button" onClick={() => navigate('/clubs')}>
                  클럽 목록
                </button>
              </div>
            </ClubState>
          </div>
        ) : (
          <>
            <header className="club-dashboard-heading">
              <div>
                <h1>월별 운영 현황</h1>
                <p>{isFutureMonth ? '예정된 대진표와 등록 참가 현황입니다. 실제 출석과는 다릅니다.' : '선택한 달의 대진표와 회원 참여를 확인합니다.'}</p>
              </div>
              <div className="club-dashboard-heading-actions">
                <div className="club-dashboard-month-nav" aria-label="기준 월 이동">
                  <button type="button" aria-label="이전 달" onClick={() => changeMonth(-1)}>‹</button>
                  <strong>{selectedMonth.year}년 {selectedMonth.month}월</strong>
                  <button type="button" aria-label="다음 달" onClick={() => changeMonth(1)}>›</button>
                </div>
                <button className="club-dashboard-create-competition" type="button" onClick={() => navigate(`/clubs/${clubPublicId}/dashboard/competitions/new`)}>
                  대진표 만들기
                </button>
              </div>
            </header>
            {dashboard.hasCompetitionHistory === false ? (
              <div className="club-dashboard-error-state club-dashboard-empty-state">
                <ClubState
                  eyebrow="CLUB"
                  title="선택한 달에 대진표가 없습니다"
                  description="다른 달의 대진표를 확인하거나 새 대진표를 만들어 보세요."
                >
                  <button
                    className="club-button primary"
                    type="button"
                    onClick={() => navigate(`/clubs/${clubPublicId}/dashboard/competitions/new`)}
                  >
                    대진표 만들기
                  </button>
                </ClubState>
              </div>
            ) : (
              <>
                <div className="club-dashboard-overview">
                  <MonthlyCompetitionsPanel
                    competitions={dashboard.competitions ?? []}
                    year={dashboard.period?.year ?? selectedMonth.year}
                    month={dashboard.period?.month ?? selectedMonth.month}
                  />
                  <DashboardStatisticsNote />
                  <DashboardKpiCards dashboard={dashboard} />
                  <MemberParticipationPanel
                    activeMemberCount={dashboard.activeMemberCount}
                    participation={dashboard.memberParticipation}
                    memberFilter={memberFilter}
                    onFilterChange={changeMemberFilter}
                    onPageChange={setMemberPage}
                  />
                </div>
              </>
            )}
          </>
        )}
    </ClubDashboardLayout>
  );
}

export default ClubDashboardPage;
