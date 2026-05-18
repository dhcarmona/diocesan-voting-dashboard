import client from './client';

export async function login(password: string): Promise<void> {
  // Server sets an HttpOnly SameSite=Strict cookie — no client-side token storage needed
  await client.post('/admin/auth/login', { password });
}

export async function checkAuth(): Promise<boolean> {
  try {
    await client.get('/admin/auth/check');
    return true;
  } catch {
    return false;
  }
}

export async function logout(): Promise<void> {
  // Server clears the session cookie
  await client.post('/admin/auth/logout');
}
