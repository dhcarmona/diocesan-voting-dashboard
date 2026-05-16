import client from './client';
import type { Gathering, GatheringVoter, QuorumStatus } from '@/types';

export async function getGatherings() {
  const res = await client.get<Gathering[]>('/gatherings');
  return res.data;
}

export async function getGathering(id: number) {
  const res = await client.get<Gathering>(`/gatherings/${id}`);
  return res.data;
}

export async function createGathering(data: { name: string; date: string; location?: string; attendanceQuorumPct: number }) {
  const res = await client.post<Gathering>('/gatherings', data);
  return res.data;
}

export async function getVoters(gatheringId: number) {
  const res = await client.get<GatheringVoter[]>(`/gatherings/${gatheringId}/voters`);
  return res.data;
}

export async function addVoter(gatheringId: number, fullName: string, phoneNumber?: string) {
  const res = await client.post<GatheringVoter>(`/gatherings/${gatheringId}/voters`, { fullName, phoneNumber });
  return res.data;
}

export async function removeVoter(gatheringId: number, voterId: number) {
  await client.delete(`/gatherings/${gatheringId}/voters/${voterId}`);
}

export async function advanceToCheckIn(gatheringId: number) {
  await client.post(`/gatherings/${gatheringId}/advance-to-check-in`);
}

export async function openSession(gatheringId: number) {
  await client.post(`/gatherings/${gatheringId}/open-session`);
}

export async function closeSession(gatheringId: number) {
  const res = await client.post<Gathering>(`/gatherings/${gatheringId}/close`);
  return res.data;
}

export async function getQuorumStatus(gatheringId: number) {
  const res = await client.get<QuorumStatus>(`/gatherings/${gatheringId}/quorum`);
  return res.data;
}

export async function getProjectorState(gatheringId: number) {
  const res = await client.get(`/gatherings/${gatheringId}/projector`);
  return res.data;
}
