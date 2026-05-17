import client from './client';
import type { VotingItem, VotingItemResult, CreateVotingItemRequest } from '@/types';

export async function getVotingItems(gatheringId: number) {
  const res = await client.get<VotingItem[]>(`/gatherings/${gatheringId}/items`);
  return res.data;
}

export async function createVotingItem(gatheringId: number, data: CreateVotingItemRequest) {
  const res = await client.post<VotingItem>(`/gatherings/${gatheringId}/items`, data);
  return res.data;
}

export async function openVotingItem(gatheringId: number, itemId: number) {
  const res = await client.post<VotingItem>(`/gatherings/${gatheringId}/items/${itemId}/open`);
  return res.data;
}

export async function closeVotingItem(gatheringId: number, itemId: number) {
  const res = await client.post<VotingItemResult>(`/gatherings/${gatheringId}/items/${itemId}/close`);
  return res.data;
}

export async function getVotingItemResult(gatheringId: number, itemId: number) {
  const res = await client.get<VotingItemResult>(`/gatherings/${gatheringId}/items/${itemId}/results`);
  return res.data;
}

export async function updateVotingItem(gatheringId: number, itemId: number, data: CreateVotingItemRequest) {
  const res = await client.put<VotingItem>(`/gatherings/${gatheringId}/items/${itemId}`, data);
  return res.data;
}

export async function deleteVotingItem(gatheringId: number, itemId: number) {
  await client.delete(`/gatherings/${gatheringId}/items/${itemId}`);
}

export async function pinProjectorResult(gatheringId: number, itemId: number) {
  await client.post(`/gatherings/${gatheringId}/projector/pin/${itemId}`);
}

export async function restartVotingItem(gatheringId: number, itemId: number) {
  const res = await client.post<VotingItem>(`/gatherings/${gatheringId}/items/${itemId}/restart`);
  return res.data;
}

export async function declareResolutionResult(gatheringId: number, itemId: number, optionId: number) {
  await client.post(`/gatherings/${gatheringId}/items/${itemId}/declare-winner`, { optionId });
}
