import api from './api';

export async function fetchCustomerBalance() {
  const response = await api.get('/customer/balance');
  return response.data;
}

export async function fetchCustomerTransactions() {
  const response = await api.get('/customer/transactions');
  return response.data;
}

export async function submitCustomerTopUp(amount) {
  const response = await api.post('/customer/topup', { amount: Number(amount) });
  return response.data;
}

export async function submitCustomerWithdraw(amount, pin) {
  // Never store PIN beyond this request payload; backend resolves card from JWT
  const response = await api.post('/customer/withdraw', {
    amount: Number(amount),
    pin,
  });
  return response.data;
}
