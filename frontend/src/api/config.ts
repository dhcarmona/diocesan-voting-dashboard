import client from './client';

export async function getPublicBaseUrl(): Promise<string> {
  const res = await client.get<{ publicBaseUrl: string }>('/config');
  return res.data.publicBaseUrl || window.location.origin;
}
