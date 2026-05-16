import client, { TOKEN_KEY } from './client';

export async function login(password: string): Promise<void> {
  const res = await client.post<{ token: string }>('/admin/auth/login', { password });
  sessionStorage.setItem(TOKEN_KEY, res.data.token);
}

export async function logout() {
  await client.post('/admin/auth/logout');
  sessionStorage.removeItem(TOKEN_KEY);
}
