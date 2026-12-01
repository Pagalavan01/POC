import api from './api';

export async function fetchAdminTransactions(params = {}) {
  const response = await api.get('/admin/transactions', { params });
  return response.data;
}
