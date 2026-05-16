import client from './client';

export async function login(username: string, password: string) {
  await client.post('/auth/login', { username, password });
}

export async function logout() {
  await client.post('/auth/logout');
}

export async function getMe() {
  const res = await client.get<{ username: string }>('/auth/me');
  return res.data;
}
