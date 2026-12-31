import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { getMyClubs } from '../../../utils/clubApi';
import { isClubOperator } from '../clubUtils';
import { errorMessage, normalizeClub, unwrapData } from '../../../page/club/clubPageUtils';
import { rememberSelectedClub } from '../../../page/club/entry/lastSelectedClubStorage';

function ClubDashboardLayout({ clubPublicId, currentUser, activeMenu, children }) {
  const navigate = useNavigate();
  const [clubs, setClubs] = useState([]);
  const [error, setError] = useState('');
  const [isClubSwitcherOpen, setIsClubSwitcherOpen] = useState(false);
  const [isMobileMenuOpen, setIsMobileMenuOpen] = useState(false);
  const currentUserId = currentUser?.userId;
  const clubSwitcherRef = useRef(null);
  const selectedClub = useMemo(
    () => clubs.find((club) => club.publicId === clubPublicId),
    [clubPublicId, clubs],
  );
  const isOwner = selectedClub?.role === 'OWNER';
  const accountMenuPath = isOwner
    ? `/clubs/${clubPublicId}/dashboard/accounts`
    : `/clubs/${clubPublicId}/dashboard/account`;
  const accountMenuLabel = isOwner ? '클럽 계정 관리' : '클럽 계정';

  useEffect(() => {
    if (currentUserId == null) {
      return undefined;
    }

    let cancelled = false;
    getMyClubs()
      .then((response) => {
        if (!cancelled) {
          const availableClubs = unwrapData(response, []).map(normalizeClub).filter(isClubOperator);
          setClubs(availableClubs);
          if (availableClubs.some((club) => club.publicId === clubPublicId)) {
            rememberSelectedClub(currentUserId, clubPublicId);
          }
        }
      })
      .catch((requestError) => {
        if (!cancelled) {
          setError(errorMessage(requestError, '운영 클럽 목록을 불러오지 못했습니다.'));
        }
      });

    return () => {
      cancelled = true;
    };
  }, [clubPublicId, currentUserId]);

  useEffect(() => {
    const closeClubSwitcher = (event) => {
      if (!clubSwitcherRef.current?.contains(event.target)) {
        setIsClubSwitcherOpen(false);
      }
    };

    document.addEventListener('mousedown', closeClubSwitcher);
    return () => document.removeEventListener('mousedown', closeClubSwitcher);
  }, []);

  return (
    <main className="club-dashboard-page">
      <aside className="club-dashboard-sidebar">
        <Link className="club-dashboard-brand" to="/" aria-label="TennisFolio 홈으로 이동">
          Tennis<span>Folio</span>
        </Link>
        <span className="club-dashboard-nav-label">CLUB</span>
        <button
          className={`club-dashboard-nav ${activeMenu === 'dashboard' ? 'active' : ''}`}
          type="button"
          onClick={() => navigate(`/clubs/${clubPublicId}/dashboard`)}
        >
          대시보드
        </button>
        <button
          className={`club-dashboard-nav ${activeMenu === 'competition-create' ? 'active' : ''}`}
          type="button"
          onClick={() => navigate(`/clubs/${clubPublicId}/dashboard/competitions/new`)}
        >
          대진표 만들기
        </button>
        <button
          className={`club-dashboard-nav ${activeMenu === 'members' ? 'active' : ''}`}
          type="button"
          onClick={() => navigate(`/clubs/${clubPublicId}/dashboard/members`)}
        >
          회원 관리
        </button>
        <button
          className={`club-dashboard-nav ${['accounts', 'account'].includes(activeMenu) ? 'active' : ''}`}
          type="button"
          onClick={() => navigate(accountMenuPath)}
        >
          {accountMenuLabel}
        </button>
        <button className={`club-dashboard-nav ${activeMenu === 'settings' ? 'active' : ''}`} type="button" onClick={() => navigate(`/clubs/${clubPublicId}/dashboard/settings`)}>
          클럽 정보 수정
        </button>
      </aside>

      <div className="club-dashboard-content">
        <header className="club-dashboard-topbar">
          <button
            className="club-dashboard-mobile-menu-trigger"
            type="button"
            aria-label="대시보드 메뉴"
            aria-expanded={isMobileMenuOpen}
            aria-controls="club-dashboard-mobile-menu"
            onClick={() => setIsMobileMenuOpen((isOpen) => !isOpen)}
          >
            <span aria-hidden="true">☰</span>
          </button>
          <div className="club-dashboard-club-switcher" ref={clubSwitcherRef}>
            <button
              className="club-dashboard-club-switcher-trigger"
              type="button"
              aria-haspopup="menu"
              aria-expanded={isClubSwitcherOpen}
              onClick={() => setIsClubSwitcherOpen((isOpen) => !isOpen)}
            >
              <strong>{selectedClub?.name ?? '클럽 선택'}</strong>
              <i aria-hidden="true">⌄</i>
            </button>
            {isClubSwitcherOpen && (
              <div className="club-dashboard-club-switcher-menu" role="menu" aria-label="운영 클럽 선택">
                <div className="club-dashboard-club-options" role="group" aria-label="운영 클럽">
                  {clubs.map((club) => (
                    <button
                      key={club.publicId}
                      type="button"
                      role="menuitemradio"
                      aria-checked={club.publicId === clubPublicId}
                      onClick={() => {
                        setIsClubSwitcherOpen(false);
                        rememberSelectedClub(currentUserId, club.publicId);
                        const accountPath = club.role === 'OWNER' ? 'accounts' : 'account';
                        const menuPath = {
                          members: 'members',
                          'competition-create': 'competitions/new',
                          settings: 'settings',
                          accounts: accountPath,
                          account: accountPath,
                        }[activeMenu] ?? '';
                        navigate(`/clubs/${club.publicId}/dashboard/${menuPath}`.replace(/\/$/, ''));
                      }}
                    >
                      {club.name}
                    </button>
                  ))}
                </div>
                <button
                  className="club-dashboard-create-club"
                  type="button"
                  role="menuitem"
                  onClick={() => {
                    setIsClubSwitcherOpen(false);
                    navigate('/clubs/new');
                  }}
                >
                  + 새 클럽 만들기
                </button>
              </div>
            )}
          </div>
          <span>클럽 {selectedClub?.role ?? '계정'} · {currentUser?.nickname ?? currentUser?.nickName ?? currentUser?.name ?? '운영자'}</span>
        </header>
        {isMobileMenuOpen && (
          <div className="club-dashboard-mobile-menu-backdrop" onClick={() => setIsMobileMenuOpen(false)}>
            <nav id="club-dashboard-mobile-menu" className="club-dashboard-mobile-menu" aria-label="대시보드 메뉴" onClick={(event) => event.stopPropagation()}>
              <header className="club-dashboard-mobile-menu-header">
                <Link
                  className="club-dashboard-mobile-brand"
                  to="/"
                  onClick={() => setIsMobileMenuOpen(false)}
                >
                  TennisFolio
                </Link>
                <button type="button" aria-label="대시보드 메뉴 닫기" onClick={() => setIsMobileMenuOpen(false)}>×</button>
              </header>
              <span className="club-dashboard-nav-label">CLUB</span>
              <button
                className={activeMenu === 'dashboard' ? 'active' : ''}
                type="button"
                onClick={() => {
                  setIsMobileMenuOpen(false);
                  navigate(`/clubs/${clubPublicId}/dashboard`);
                }}
              >
                대시보드
              </button>
              <button
                className={activeMenu === 'competition-create' ? 'active' : ''}
                type="button"
                onClick={() => {
                  setIsMobileMenuOpen(false);
                  navigate(`/clubs/${clubPublicId}/dashboard/competitions/new`);
                }}
              >
                대진표 만들기
              </button>
              <button
                className={activeMenu === 'members' ? 'active' : ''}
                type="button"
                onClick={() => {
                  setIsMobileMenuOpen(false);
                  navigate(`/clubs/${clubPublicId}/dashboard/members`);
                }}
              >
                회원 관리
              </button>
              <button
                className={['accounts', 'account'].includes(activeMenu) ? 'active' : ''}
                type="button"
                onClick={() => {
                  setIsMobileMenuOpen(false);
                  navigate(accountMenuPath);
                }}
              >
                {accountMenuLabel}
              </button>
              <button className={activeMenu === 'settings' ? 'active' : ''} type="button" onClick={() => {
                setIsMobileMenuOpen(false);
                navigate(`/clubs/${clubPublicId}/dashboard/settings`);
              }}>
                클럽 정보 수정
              </button>
            </nav>
          </div>
        )}
        {error && <p className="club-notice danger">{error}</p>}
        {children}
      </div>
    </main>
  );
}

export default ClubDashboardLayout;
