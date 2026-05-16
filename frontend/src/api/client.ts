import axios from 'axios';

export const TOKEN_KEY = 'episcovoto_admin_token';

const client = axios.create({
  baseURL: '/api',
});

client.interceptors.request.use((config) => {
  const token = sessionStorage.getItem(TOKEN_KEY);
  if (token) {
    config.headers['X-Admin-Token'] = token;
  }
  return config;
});

client.interceptors.response.use(
  (res) => res,
  (err) => {
    if (err.response?.status === 401) {
      window.location.href = '/admin/login';
    }
    return Promise.reject(err);
  }
);

export default client;
