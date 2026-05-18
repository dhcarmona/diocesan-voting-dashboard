import axios from 'axios';

const client = axios.create({
  baseURL: '/api',
  withCredentials: true,
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
});

client.interceptors.response.use(
  (res) => res,
  (err) => {
    // Redirect to login on 401, but not if already on the login page (avoids redirect loops)
    if (err.response?.status === 401 && !window.location.pathname.endsWith('/login')) {
      window.location.href = '/admin/login';
    }
    return Promise.reject(err);
  }
);

export default client;
