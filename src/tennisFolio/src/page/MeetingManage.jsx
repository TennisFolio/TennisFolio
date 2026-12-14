import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  createMeetingCompetitionWithOptions,
  addManagedParticipant,
  updateManagedParticipant,
  deleteManagedParticipant,
  deleteMeetingCompetition,
  getPublicMeeting,
} from '../utils/meetingApi';
import {
  createClubMeetingCompetitionWithOptions,
  deleteClubMeetingCompetition,
  addClubMeetingParticipants,
  getClub,
  getClubMembers,
  getClubMeeting,
} from '../utils/clubApi';
import MeetingConfirmModal from '../components/meeting/shared/MeetingConfirmModal';
import MeetingManageOverviewPanel from '../components/meeting/manage/MeetingManageOverviewPanel';
import MeetingManageOperationsPanel from '../components/meeting/manage/MeetingManageOperationsPanel';
import MeetingParticipantAddPanel from '../components/meeting/manage/MeetingParticipantAddPanel';
import MeetingParticipantEditPanel from '../components/meeting/manage/MeetingParticipantEditPanel';
import MeetingRosterSections from '../components/meeting/shared/MeetingRosterSections';
import { groupAttendances, normalizeAttendances } from '../components/meeting/shared/meetingAttendanceUtils';
import { getSameGenderDoublesOnlyUnavailableReason } from '../hooks/competitionCreateFormConfig';
import './Meeting.css';
import MeetingToast from './MeetingToast';

function MeetingManage({ initialMeeting = null, initialNotice = null }) {
  const { clubPublicId, publicId } = useParams();
  const navigate = useNavigate();
  const [meeting, setMeeting] = useState(initialMeeting);
  const [isLoading, setIsLoading] = useState(true);
  const [attendeeToDelete, setAttendeeToDelete] = useState(null);
  const [participantToEdit, setParticipantToEdit] = useState(null);
  const [competitionDeleteRequested, setCompetitionDeleteRequested] =
    useState(false);
  const [sameGenderDoublesOnly, setSameGenderDoublesOnly] = useState(false);
  const [skillBalancedSchedule, setSkillBalancedSchedule] = useState(false);
  const [notice, setNotice] = useState(initialNotice);
  const [errorMessage, setErrorMessage] = useState('');
  const [clubMembers, setClubMembers] = useState([]);
  const [clubSkillTiers, setClubSkillTiers] = useState([]);
  const [memberQuery, setMemberQuery] = useState('');
  const [isParticipantSubmitting, setIsParticipantSubmitting] = useState(false);
  const [participantAddOpen, setParticipantAddOpen] = useState(false);

  const attendances = useMemo(() => normalizeAttendances(meeting), [meeting]);
  const groupedAttendances = useMemo(
    () => groupAttendances(attendances),
    [attendances],
  );
  const attendanceStatusCounts = useMemo(
    () =>
      attendances.reduce(
        (counts, attendance) => ({
          ...counts,
          [attendance.attendanceStatus]: (counts[attendance.attendanceStatus] ?? 0) + 1,
        }),
        { ATTENDING: 0, WAITING: 0, NOT_ATTENDING: 0 },
      ),
    [attendances],
  );
  const meetingEditDisabled = Boolean(meeting?.competitionCreated);
  const registeredClubMemberIds = useMemo(
    () => new Set(attendances.map((attendance) => attendance.clubMemberId).filter(Boolean)),
    [attendances],
  );
  const selectableClubMembers = useMemo(
    () => clubMembers.map((member) => ({
      ...member,
      alreadyAdded: registeredClubMemberIds.has(member.id),
    })),
    [clubMembers, registeredClubMemberIds],
  );
  const attendingGenderCounts = useMemo(
    () =>
      attendances.reduce(
        (counts, attendance) => {
          if (attendance.attendanceStatus !== 'ATTENDING') {
            return counts;
          }
          if (attendance.gender === 'MALE') {
            return { ...counts, maleCount: counts.maleCount + 1 };
          }
          if (attendance.gender === 'FEMALE') {
            return { ...counts, femaleCount: counts.femaleCount + 1 };
          }
          return counts;
        },
        { maleCount: 0, femaleCount: 0 },
      ),
    [attendances],
  );
  const sameGenderDoublesOnlyUnavailableReason = useMemo(
    () =>
      getSameGenderDoublesOnlyUnavailableReason({
        maleCount: attendingGenderCounts.maleCount,
        femaleCount: attendingGenderCounts.femaleCount,
        totalGames: meeting?.totalGames ?? 0,
      }),
    [attendingGenderCounts, meeting?.totalGames],
  );
  const sameGenderDoublesOnlyUnavailable =
    sameGenderDoublesOnly && Boolean(sameGenderDoublesOnlyUnavailableReason);
  const skillBalancedScheduleUnavailableReason = useMemo(() => {
    const activeTierIds = new Set(clubSkillTiers.map((tier) => String(tier.id)));
    const missingParticipantNames = attendances
      .filter(
        (attendance) =>
          attendance.attendanceStatus === 'ATTENDING' &&
          (!attendance.clubSkillTierId || !activeTierIds.has(String(attendance.clubSkillTierId))),
      )
      .map((attendance) => attendance.participantName);

    return missingParticipantNames.length
      ? `실력 등급이 설정되지 않은 참석자: ${missingParticipantNames.join(', ')}`
      : '';
  }, [attendances, clubSkillTiers]);
  const skillBalancedScheduleUnavailable =
    skillBalancedSchedule && Boolean(skillBalancedScheduleUnavailableReason);

  const loadMeeting = useCallback(
    () => {
      const request = clubPublicId
        ? getClubMeeting(clubPublicId, publicId)
        : getPublicMeeting(publicId);

      return request.then((response) => {
        const nextMeeting = response.data.data;
        if (!clubPublicId && nextMeeting?.ownedByCurrentUser !== true) {
          throw new Error('FORBIDDEN_MEETING_OWNER');
        }
        setMeeting(nextMeeting);
      });
    },
    [clubPublicId, publicId],
  );

  useEffect(() => {
    let cancelled = false;

    const meetingRequest = clubPublicId
      ? getClubMeeting(clubPublicId, publicId)
      : getPublicMeeting(publicId);

    meetingRequest
      .then((meetingResponse) => {
        if (cancelled) {
          return;
        }
        const nextMeeting = meetingResponse.data.data;
        if (!clubPublicId && nextMeeting?.ownedByCurrentUser !== true) {
          setMeeting(null);
          setErrorMessage('모임을 관리할 권한이 없습니다.');
          return;
        }
        setMeeting(nextMeeting);
      })
      .catch((error) => {
        if (!cancelled) {
          const status = error.response?.status;
          if (clubPublicId && (status === 401 || status === 403)) {
            navigate(`/meetings/${publicId}`, { replace: true });
            return;
          }

          setErrorMessage(
            status === 401
              ? '로그인이 필요합니다.'
              : '관리 화면을 불러오지 못했습니다.',
          );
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
  }, [clubPublicId, navigate, publicId]);

  useEffect(() => {
    if (!clubPublicId) {
      setClubMembers([]);
      return undefined;
    }

    let cancelled = false;
    getClubMembers(clubPublicId, memberQuery.trim())
      .then((response) => {
        if (!cancelled) {
          setClubMembers(response.data.data || []);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setClubMembers([]);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [clubPublicId, memberQuery]);

  useEffect(() => {
    if (!clubPublicId) {
      setClubSkillTiers([]);
      return undefined;
    }

    let cancelled = false;
    getClub(clubPublicId)
      .then((response) => {
        if (!cancelled) {
          setClubSkillTiers(response.data.data?.skillTiers || []);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setClubSkillTiers([]);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [clubPublicId]);

  const showNotice = (type, message) => {
    setNotice({ type, message });
  };

  const isGuestPromotion = (participant) => {
    if (!participant.clubMemberId) {
      return false;
    }

    const selectedMember = clubMembers.find((member) => member.id === participant.clubMemberId);
    return Boolean(
      selectedMember &&
        attendances.some(
          (attendance) =>
            attendance.participantType === 'GUEST' &&
            attendance.participantName === selectedMember.name &&
            attendance.gender === selectedMember.gender,
        ),
    );
  };

  const handleAddParticipant = async (participant) => {
    try {
      setIsParticipantSubmitting(true);
      const promotedGuest = isGuestPromotion(participant);
      await addManagedParticipant(publicId, participant);
      await loadMeeting();
      showNotice(
        'success',
        promotedGuest
          ? '기존 게스트 참가자를 클럽원으로 전환했어요.'
          : '참가자를 추가했습니다.',
      );
      return true;
    } catch (error) {
      showNotice(
        'error',
        error.response?.data?.message || '참가자를 추가하지 못했습니다.',
      );
      return false;
    } finally {
      setIsParticipantSubmitting(false);
    }
  };

  const handleAddClubMembers = async ({ clubMemberIds, attendanceStatus }) => {
    try {
      setIsParticipantSubmitting(true);
      await addClubMeetingParticipants(clubPublicId, publicId, {
        clubMemberIds,
        attendanceStatus,
      });
      await loadMeeting();
      showNotice('success', `${clubMemberIds.length}명의 클럽원을 참가자로 추가했습니다.`);
      return true;
    } catch (error) {
      showNotice(
        'error',
        error.response?.data?.message || '클럽원을 참가자로 추가하지 못했습니다.',
      );
      return false;
    } finally {
      setIsParticipantSubmitting(false);
    }
  };

  const handleCreateCompetition = async () => {
    if (sameGenderDoublesOnlyUnavailable) {
      showNotice('error', sameGenderDoublesOnlyUnavailableReason);
      return;
    }
    if (skillBalancedScheduleUnavailable) {
      showNotice('error', skillBalancedScheduleUnavailableReason);
      return;
    }

    try {
      const response = clubPublicId
        ? await createClubMeetingCompetitionWithOptions(clubPublicId, publicId, {
          sameGenderDoublesOnly,
          skillBalancedSchedule,
          })
        : await createMeetingCompetitionWithOptions(publicId, {
            sameGenderDoublesOnly,
          });
      showNotice('success', '대진표를 생성했습니다.');
      await loadMeeting();
      if (response.data.data?.publicId) {
        navigate(`/competitions/${response.data.data.publicId}`);
      }
    } catch (error) {
      showNotice('error', error.response?.data?.message || '대진표를 생성하지 못했습니다.');
    }
  };

  const handleDeleteCompetition = async () => {
    if (clubPublicId) {
      await deleteClubMeetingCompetition(clubPublicId, publicId);
    } else {
      await deleteMeetingCompetition(publicId);
    }
    await loadMeeting();
      showNotice('success', '대진표와 입력된 경기 결과를 삭제했습니다.');
    setCompetitionDeleteRequested(false);
  };

  const handleCopyShareLink = async () => {
    const shareUrl = `${window.location.origin}/meetings/${publicId}`;
    try {
      await navigator.clipboard.writeText(shareUrl);
      showNotice('success', '참석 응답 링크를 복사했습니다.');
    } catch {
      showNotice('error', `참석 응답 링크를 복사하지 못했습니다. ${shareUrl}`);
    }
  };

  const handleUpdateParticipant = async (participant) => {
    if (!participantToEdit) {
      return false;
    }

    setIsParticipantSubmitting(true);
    try {
      await updateManagedParticipant(publicId, participantToEdit.id, participant);
      await loadMeeting();
      showNotice('success', '참가자 정보를 수정했습니다.');
      return true;
    } catch (error) {
      showNotice(
        'error',
        error.response?.data?.message || '참가자 정보를 수정하지 못했습니다.',
      );
      return false;
    } finally {
      setIsParticipantSubmitting(false);
    }
  };

  const handleDeleteAttendance = async () => {
    if (!attendeeToDelete) {
      return;
    }

    try {
      await deleteManagedParticipant(publicId, attendeeToDelete.id);
      await loadMeeting();
      showNotice('success', `${attendeeToDelete.participantName} 참석 응답을 삭제했습니다.`);
      setAttendeeToDelete(null);
    } catch (error) {
      showNotice(
        'error',
        error.response?.data?.message || '참석 응답을 삭제하지 못했습니다.',
      );
    }
  };

  if (isLoading) {
    return (
      <main className="meeting-page">
        <p className="meeting-state">불러오는 중입니다.</p>
      </main>
    );
  }

  if (!meeting) {
    return (
      <main className="meeting-page">
        <p className="meeting-state meeting-error">{errorMessage}</p>
      </main>
    );
  }

  return (
    <main className="meeting-page manage">
      <div className="meeting-manage-grid">
        <MeetingManageOverviewPanel
          meeting={meeting}
          attendances={attendances}
          editDisabled={meetingEditDisabled}
          onCopyShareLink={handleCopyShareLink}
          onEditMeeting={() =>
            navigate(
              clubPublicId
                ? `/clubs/${clubPublicId}/meetings/${publicId}/edit`
                : `/meetings/${publicId}/edit`,
            )
          }
        />

        <MeetingManageOperationsPanel
          meeting={meeting}
          onOpenCompetition={() => navigate(`/competitions/${meeting.competitionPublicId}`)}
          onCreateCompetition={handleCreateCompetition}
          onAskDeleteCompetition={() => setCompetitionDeleteRequested(true)}
          sameGenderDoublesOnly={sameGenderDoublesOnly}
          onSameGenderDoublesOnlyChange={setSameGenderDoublesOnly}
          isClubMeeting={Boolean(clubPublicId)}
          skillBalancedSchedule={skillBalancedSchedule}
          onSkillBalancedScheduleChange={setSkillBalancedSchedule}
          sameGenderDoublesOnlyUnavailable={sameGenderDoublesOnlyUnavailable}
          sameGenderDoublesOnlyUnavailableReason={sameGenderDoublesOnlyUnavailableReason}
          skillBalancedScheduleUnavailable={skillBalancedScheduleUnavailable}
          skillBalancedScheduleUnavailableReason={skillBalancedScheduleUnavailableReason}
          attendanceStatusCounts={attendanceStatusCounts}
        />

        <button
          className="meeting-participant-add-trigger"
          type="button"
          onClick={() => setParticipantAddOpen(true)}
          disabled={meetingEditDisabled || meeting.status !== 'OPEN'}
        >
          참가자 추가
        </button>

        <div className="meeting-roster-guide">
          {clubPublicId ? (
            <section className="meeting-operator-guide" aria-label="참석 관리 안내">
              <div>
                <strong>참석자 관리</strong>
                <p>클럽원을 추가하고 참석 상태를 선택하세요. 참석자만 대진표에 포함됩니다.</p>
              </div>
            </section>
          ) : (
            <p className="meeting-participant-edit-hint">
              참가자를 선택하면 정보를 수정할 수 있어요.
            </p>
          )}
        </div>

        <MeetingRosterSections
          groupedAttendances={groupedAttendances}
          meeting={meeting}
          emptyMessage={null}
          onAskDelete={setAttendeeToDelete}
          onSelectAttendance={setParticipantToEdit}
        />
      </div>

      {participantAddOpen && (
        <div
          className="meeting-participant-sheet-backdrop"
          role="presentation"
          onClick={() => !isParticipantSubmitting && setParticipantAddOpen(false)}
        >
          <MeetingParticipantAddPanel
            isClubMeeting={Boolean(clubPublicId)}
            members={selectableClubMembers}
            skillTiers={clubSkillTiers}
            query={memberQuery}
            onQueryChange={setMemberQuery}
            onSubmit={async (participant) => {
              const added = participant.clubMemberIds
                ? await handleAddClubMembers(participant)
                : await handleAddParticipant(participant);
              if (added) {
                setParticipantAddOpen(false);
              }
              return added;
            }}
            onClose={() => setParticipantAddOpen(false)}
            isSubmitting={isParticipantSubmitting}
            disabled={meetingEditDisabled || meeting.status !== 'OPEN'}
          />
        </div>
      )}

      {participantToEdit && (
        <div
          className="meeting-participant-sheet-backdrop"
          role="presentation"
          onClick={() => !isParticipantSubmitting && setParticipantToEdit(null)}
        >
          <MeetingParticipantEditPanel
            attendance={participantToEdit}
            isClubMeeting={Boolean(clubPublicId)}
            skillTiers={clubSkillTiers}
            onSubmit={handleUpdateParticipant}
            onClose={() => setParticipantToEdit(null)}
            isSubmitting={isParticipantSubmitting}
            disabled={meetingEditDisabled || meeting.status !== 'OPEN'}
          />
        </div>
      )}

      {attendeeToDelete && (
        <MeetingConfirmModal
          title={`${attendeeToDelete.participantName} 선수를 삭제하시겠습니까?`}
          description="삭제하면 이 모임의 참석 응답에서 제거됩니다."
          confirmLabel="삭제"
          onCancel={() => setAttendeeToDelete(null)}
          onConfirm={handleDeleteAttendance}
        />
      )}
      {competitionDeleteRequested && (
        <MeetingConfirmModal
          title="생성된 대진표를 삭제하시겠습니까?"
          description="생성된 경기와 입력한 점수는 삭제됩니다. 모임 정보와 참석자 명단은 유지되며, 삭제 후 새 대진표를 만들 수 있습니다."
          confirmLabel="대진표 삭제"
          onCancel={() => setCompetitionDeleteRequested(false)}
          onConfirm={handleDeleteCompetition}
        />
      )}
      <MeetingToast notice={notice} onClose={() => setNotice(null)} />
    </main>
  );
}

export default MeetingManage;
