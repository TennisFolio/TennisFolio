import { apiRequestSilent } from './apiClient';

export const getMyClubs = () => apiRequestSilent.get('/api/clubs');

export const getClubDashboard = (publicId, { year, month, memberFilter = 'all', page = 0 }) =>
  apiRequestSilent.get(`/api/clubs/${publicId}/dashboard`, {
    year,
    month,
    memberFilter,
    page,
  });

export const createClub = (club) => apiRequestSilent.post('/api/clubs', club);

export const getClub = (publicId) => apiRequestSilent.get(`/api/clubs/${publicId}`);

export const updateClub = (publicId, club) =>
  apiRequestSilent.patch(`/api/clubs/${publicId}`, club);

export const deleteClub = (publicId) =>
  apiRequestSilent.delete(`/api/clubs/${publicId}`);

export const getClubAccounts = (publicId) =>
  apiRequestSilent.get(`/api/clubs/${publicId}/accounts`);

export const getClubAccount = (publicId, clubAccountId) =>
  apiRequestSilent.get(`/api/clubs/${publicId}/accounts/${clubAccountId}`);

export const updateClubAccountRole = (publicId, clubAccountId, role) =>
  apiRequestSilent.patch(`/api/clubs/${publicId}/accounts/${clubAccountId}/role`, { role });

export const removeClubAccount = (publicId, clubAccountId) =>
  apiRequestSilent.delete(`/api/clubs/${publicId}/accounts/${clubAccountId}`);

export const getMyClubAccount = (publicId) =>
  apiRequestSilent.get(`/api/clubs/${publicId}/account`);

export const leaveClub = (publicId) =>
  apiRequestSilent.delete(`/api/clubs/${publicId}/account`);

export const getClubAccountInvitation = (publicId) =>
  apiRequestSilent.get(`/api/clubs/${publicId}/account-invitation`);

export const issueClubAccountInvitation = (publicId) =>
  apiRequestSilent.post(`/api/clubs/${publicId}/account-invitation`);

export const closeClubAccountInvitation = (publicId) =>
  apiRequestSilent.delete(`/api/clubs/${publicId}/account-invitation`);

export const previewClubAccountInvitation = (token) =>
  apiRequestSilent.get(`/api/club-account-invitations/${encodeURIComponent(token)}`);

export const acceptClubAccountInvitation = (token) =>
  apiRequestSilent.post(`/api/club-account-invitations/${encodeURIComponent(token)}/accept`);

export const getClubMembers = (publicId, keyword = '') =>
  apiRequestSilent.get(`/api/clubs/${publicId}/members`, { keyword });

export const getClubManagementMembers = (publicId, { memberStatus, keyword } = {}) =>
  apiRequestSilent.get(`/api/clubs/${publicId}/members/management`, {
    memberStatus,
    keyword,
  });

export const getClubManagementMember = (publicId, memberId) =>
  apiRequestSilent.get(`/api/clubs/${publicId}/members/management/${memberId}`);

export const addClubMember = (publicId, member) =>
  apiRequestSilent.post(`/api/clubs/${publicId}/members`, member);

export const addClubMembers = (publicId, members) =>
  apiRequestSilent.post(`/api/clubs/${publicId}/members/bulk`, { members });

export const updateClubMember = (publicId, memberId, member) =>
  apiRequestSilent.patch(`/api/clubs/${publicId}/members/${memberId}`, member);

export const updateClubMemberStatus = (publicId, memberId, memberStatus, statusDate) =>
  apiRequestSilent.patch(`/api/clubs/${publicId}/members/${memberId}/status`, {
    memberStatus,
    ...(statusDate ? { statusDate } : {}),
  });

export const deleteClubMember = (publicId, memberId) =>
  apiRequestSilent.delete(`/api/clubs/${publicId}/members/${memberId}`);

export const getClubCompetitions = (publicId) =>
  apiRequestSilent.get(`/api/clubs/${publicId}/competitions`);

export const getClubReusableParticipants = (clubPublicId, competitionPublicId) =>
  apiRequestSilent.get(`/api/clubs/${clubPublicId}/competitions/${competitionPublicId}/reusable-participants`);

export const getClubReuseCandidates = (clubPublicId, page = 0) =>
  apiRequestSilent.get(`/api/clubs/${clubPublicId}/competitions/reuse-candidates`, { page });
