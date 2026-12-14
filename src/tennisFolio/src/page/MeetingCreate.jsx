import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { default_oauth_provider } from '@/constants';
import { getCurrentUser, loginWithProvider } from '../utils/authApi';
import {
  createMeeting,
  isAuthenticationRequiredError,
} from '../utils/meetingApi';
import { createClubMeeting, getClub, getClubMeeting, getClubMeetings } from '../utils/clubApi';
import MeetingBasicInfoStep from '../components/meeting/shared/MeetingBasicInfoStep';
import MeetingSettingsStep from '../components/meeting/shared/MeetingSettingsStep';
import {
  buildDateTime,
  toNumberOrNull,
} from '../components/meeting/shared/meetingFormUtils';
import './Meeting.css';

const createInitialForm = (isClubMeeting = false) => {
  const today = new Date();
  return {
  title: isClubMeeting ? `${today.getMonth() + 1}월 ${today.getDate()}일 테니스 모임` : '',
  date: new Date().toISOString().slice(0, 10),
  startTime: '14:00',
  endTime: '18:00',
  note: '',
  quotaMode: 'NONE',
  maxParticipants: '',
  maxMaleParticipants: '',
  maxFemaleParticipants: '',
  courtCount: '1',
  totalGames: '8',
  };
};

function MeetingCreate() {
  const { clubPublicId } = useParams();
  const navigate = useNavigate();
  const [step, setStep] = useState(1);
  const [form, setForm] = useState(() => createInitialForm(Boolean(clubPublicId)));
  const [club, setClub] = useState(null);
  const [errorMessage, setErrorMessage] = useState('');
  const [authRequired, setAuthRequired] = useState(false);
  const [isCheckingAuth, setIsCheckingAuth] = useState(true);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [recentMeeting, setRecentMeeting] = useState(null);

  const startAt = useMemo(
    () => buildDateTime(form.date, form.startTime),
    [form.date, form.startTime],
  );
  const endAt = useMemo(
    () => buildDateTime(form.date, form.endTime),
    [form.date, form.endTime],
  );

  const updateField = (field, value) => {
    setForm((current) => ({ ...current, [field]: value }));
    setErrorMessage('');
  };

  useEffect(() => {
    let cancelled = false;

    getCurrentUser()
      .then(() => {
        if (!cancelled) {
          setAuthRequired(false);
          setErrorMessage('');
        }
      })
      .catch((error) => {
        if (!cancelled) {
          if (isAuthenticationRequiredError(error)) {
            setAuthRequired(true);
            setErrorMessage('로그인 후 모임을 만들 수 있습니다.');
          } else {
            setErrorMessage('로그인 상태를 확인하지 못했습니다.');
          }
        }
      })
      .finally(() => {
        if (!cancelled) {
          setIsCheckingAuth(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, []);

  useEffect(() => {
    if (!clubPublicId) {
      setClub(null);
      return;
    }

    let cancelled = false;

    getClub(clubPublicId)
      .then((response) => {
        if (!cancelled) {
          setClub(response.data.data);
        }
      })
      .catch((error) => {
        if (!cancelled) {
          setErrorMessage(
            error.response?.data?.message || '클럽 정보를 불러오지 못했습니다.',
          );
        }
      });

    return () => {
      cancelled = true;
    };
  }, [clubPublicId]);

  useEffect(() => {
    if (!clubPublicId) {
      setRecentMeeting(null);
      return undefined;
    }

    let cancelled = false;
    getClubMeetings(clubPublicId)
      .then(async (response) => {
        const latestMeeting = response.data.data?.[0];
        if (cancelled || !latestMeeting) {
          if (!cancelled) setRecentMeeting(null);
          return;
        }
        const detailResponse = await getClubMeeting(clubPublicId, latestMeeting.publicId);
        if (!cancelled) {
          setRecentMeeting(detailResponse.data.data || null);
        }
      })
      .catch(() => {
        if (!cancelled) setRecentMeeting(null);
      });
    return () => { cancelled = true; };
  }, [clubPublicId]);

  const applyRecentMeetingSettings = () => {
    if (!recentMeeting) return;
    setForm((current) => ({
      ...current,
      courtCount: String(recentMeeting.courtCount || current.courtCount),
      totalGames: String(recentMeeting.totalGames || current.totalGames),
      maxParticipants: recentMeeting.maxParticipants != null ? String(recentMeeting.maxParticipants) : '',
      maxMaleParticipants: recentMeeting.maxMaleParticipants != null ? String(recentMeeting.maxMaleParticipants) : '',
      maxFemaleParticipants: recentMeeting.maxFemaleParticipants != null ? String(recentMeeting.maxFemaleParticipants) : '',
      quotaMode: recentMeeting.maxParticipants != null
        ? 'TOTAL'
        : recentMeeting.maxMaleParticipants != null || recentMeeting.maxFemaleParticipants != null
          ? 'GENDER'
          : 'NONE',
    }));
  };

  const validateStepOne = () => {
    if (!form.title.trim()) {
      return '모임 이름을 입력해주세요.';
    }
    if (new Date(endAt).getTime() <= new Date(startAt).getTime()) {
      return '종료 시간은 시작 시간 이후여야 합니다.';
    }
    return '';
  };

  const validateStepTwo = () => {
    if (Number(form.courtCount) < 1 || Number(form.totalGames) < 1) {
      return '코트 수와 총 경기 수는 1 이상이어야 합니다.';
    }
    if (form.quotaMode === 'TOTAL' && Number(form.maxParticipants) < 1) {
      return '전체 정원은 1명 이상이어야 합니다.';
    }
    if (
      form.quotaMode === 'GENDER' &&
      (Number(form.maxMaleParticipants) < 1 ||
        Number(form.maxFemaleParticipants) < 1)
    ) {
      return '남성/여성 정원은 각각 1명 이상이어야 합니다.';
    }
    return '';
  };

  const handleNext = () => {
    const message = validateStepOne();
    if (message) {
      setErrorMessage(message);
      return;
    }
    setStep(2);
  };

  const handleSubmit = async () => {
    const message = validateStepOne() || validateStepTwo();
    if (message) {
      setErrorMessage(message);
      return;
    }

    const payload = {
      title: form.title.trim(),
      startAt,
      endAt,
      note: form.note.trim() || null,
      maxParticipants:
        form.quotaMode === 'TOTAL' ? toNumberOrNull(form.maxParticipants) : null,
      maxMaleParticipants:
        form.quotaMode === 'GENDER'
          ? toNumberOrNull(form.maxMaleParticipants)
          : null,
      maxFemaleParticipants:
        form.quotaMode === 'GENDER'
          ? toNumberOrNull(form.maxFemaleParticipants)
          : null,
      courtCount: Number(form.courtCount),
      totalGames: Number(form.totalGames),
    };

    try {
      setIsSubmitting(true);
      const response = clubPublicId
        ? await createClubMeeting(clubPublicId, payload)
        : await createMeeting(payload);
      const nextPublicId = response.data.data.publicId;
      navigate(
        clubPublicId
          ? `/clubs/${clubPublicId}/meetings/${nextPublicId}/manage`
          : `/meetings/${nextPublicId}`,
      );
    } catch (error) {
      if (isAuthenticationRequiredError(error)) {
        setAuthRequired(true);
        setErrorMessage('로그인 후 모임을 만들 수 있습니다.');
      } else {
        setErrorMessage(error.response?.data?.message || '모임을 만들지 못했습니다.');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <main className="meeting-page">
      <header className="meeting-header">
        <h1>{clubPublicId ? '클럽 모임 만들기' : '모임 만들기'}</h1>
        <p>
          {clubPublicId && club
            ? `이 모임은 ${club.name}에 연결됩니다.`
            : '참석 확인에 필요한 정보와 대진표 생성 조건을 나눠 입력합니다.'}
        </p>
        <div className="meeting-stepper" aria-hidden="true">
          <span className="meeting-step active" />
          <span className={`meeting-step ${step === 2 ? 'active' : ''}`} />
        </div>
        {clubPublicId && recentMeeting && (
          <button type="button" className="meeting-button" onClick={applyRecentMeetingSettings}>
            지난 모임 설정 불러오기
          </button>
        )}
      </header>

      {errorMessage && !authRequired && (
        <p className="meeting-state meeting-error">{errorMessage}</p>
      )}

      {isCheckingAuth && <p className="meeting-state">로그인 상태를 확인하는 중입니다.</p>}

      {!isCheckingAuth && authRequired && (
        <section className="meeting-state meeting-error">
          <p>로그인 후 모임을 만들 수 있습니다.</p>
          <button
            type="button"
            className="meeting-button primary"
            onClick={() => loginWithProvider(default_oauth_provider)}
          >
            로그인하기
          </button>
        </section>
      )}

      {!isCheckingAuth && !authRequired && step === 1 ? (
        <MeetingBasicInfoStep
          form={form}
          onFieldChange={updateField}
          onPrevious={() =>
            navigate(clubPublicId ? `/clubs/${clubPublicId}` : '/meetings')
          }
          onNext={handleNext}
        />
      ) : null}

      {!isCheckingAuth && !authRequired && step === 2 ? (
        <MeetingSettingsStep
          form={form}
          isSubmitting={isSubmitting}
          submitLabel={clubPublicId ? '클럽 모임 만들기' : '모임 만들기'}
          submittingLabel="생성 중"
          onFieldChange={updateField}
          onPrevious={() => setStep(1)}
          onSubmit={handleSubmit}
        />
      ) : null}
    </main>
  );
}

export default MeetingCreate;
