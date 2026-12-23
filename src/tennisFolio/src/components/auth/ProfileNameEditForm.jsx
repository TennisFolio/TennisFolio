import { useRef, useState } from 'react';
import './ProfileSetupSheet.css';
import './ProfileNameEditForm.css';

function ProfileNameEditForm({ currentName, isSaving, onSubmit, onCancel }) {
  const [nickName, setNickName] = useState(currentName ?? '');
  const [errorMessage, setErrorMessage] = useState('');
  const submittingRef = useRef(false);
  const trimmedName = nickName.trim();
  const canSubmit = trimmedName.length >= 1
    && trimmedName.length <= 10
    && trimmedName !== (currentName ?? '').trim()
    && !isSaving;

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (!canSubmit || submittingRef.current) {
      return;
    }
    submittingRef.current = true;
    setErrorMessage('');
    try {
      await onSubmit(trimmedName);
    } catch (error) {
      setErrorMessage(error?.response?.status === 401
        ? '로그인이 만료되었습니다. 다시 로그인한 뒤 변경해 주세요.'
        : '닉네임을 저장하지 못했습니다. 다시 시도해 주세요.');
    } finally {
      submittingRef.current = false;
    }
  };

  return (
    <form className="profile-name-edit-form" onSubmit={handleSubmit} aria-busy={isSaving}>
      <label className="profile-field">
        <span>닉네임</span>
        <input
          value={nickName}
          maxLength={10}
          autoFocus
          autoComplete="nickname"
          disabled={isSaving}
          aria-describedby="profile-name-hint profile-name-error"
          onChange={(event) => {
            setNickName(event.target.value);
            setErrorMessage('');
          }}
        />
      </label>
      <div className="profile-name-edit-hint" id="profile-name-hint">
        <span>닉네임은 1~10자로 입력해 주세요.</span>
        <span>{trimmedName.length}/10</span>
      </div>
      <p className="profile-name-edit-error" id="profile-name-error" role="alert">
        {errorMessage}
      </p>
      <div className="profile-name-edit-actions">
        <button type="button" className="account-logout-button" disabled={isSaving} onClick={onCancel}>
          취소
        </button>
        <button type="submit" className="profile-submit" disabled={!canSubmit}>
          {isSaving ? '저장 중...' : '저장'}
        </button>
      </div>
    </form>
  );
}

export default ProfileNameEditForm;
