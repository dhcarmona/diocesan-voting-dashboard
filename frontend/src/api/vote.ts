import client from './client';
import type { VoterSummaryResponse, VotingItem } from '@/types';

export async function checkInWithToken(token: string) {
  const res = await client.post<VoterSummaryResponse>('/vote/check-in', { token });
  return res.data;
}

export async function checkInWithCode(backupCode: string) {
  const res = await client.post<VoterSummaryResponse>('/vote/check-in/code', { backupCode });
  return res.data;
}

export async function getVoterMe(token: string) {
  const res = await client.get<VoterSummaryResponse>('/vote/me', {
    headers: { 'X-Voter-Token': token },
  });
  return res.data;
}

export async function getCurrentItem(token: string): Promise<VotingItem | null> {
  const r = await client.get('/vote/current-item', {
    headers: { 'X-Voter-Token': token },
  });
  if (r.status === 204 || !r.data) return null;
  return r.data as VotingItem;
}

export async function castVote(token: string, optionId: number) {
  await client.post('/vote/submit', { token, optionId });
}
