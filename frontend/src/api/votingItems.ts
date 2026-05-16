import client from './client';
import type { VotingItem, VotingItemResult, CreateVotingItemRequest } from '@/types';

export async function getVotingItems(gatheringId: number) {
  const res = await client.get<VotingItem[]>(`/gatherings/${gatheringId}/voting-items`);
  return res.data;
}

export async function createVotingItem(gatheringId: number, data: CreateVotingItemRequest) {
  const res = await client.post<VotingItem>(`/gatherings/${gatheringId}/voting-items`, data);
  return res.data;
}

export async function openVotingItem(gatheringId: number, itemId: number) {
  const res = await client.post<VotingItem>(`/gatherings/${gatheringId}/voting-items/${itemId}/open`);
  return res.data;
}

export async function closeVotingItem(gatheringId: number, itemId: number) {
  const res = await client.post<VotingItemResult>(`/gatherings/${gatheringId}/voting-items/${itemId}/close`);
  return res.data;
}

export async function getVotingItemResult(gatheringId: number, itemId: number) {
  const res = await client.get<VotingItemResult>(`/gatherings/${gatheringId}/voting-items/${itemId}/results`);
  return res.data;
}
