import api from './api';

export async function fetchCustomerBalance() {
  const response = await api.get('/customer/balance');
  return response.data;
}

export async function fetchCustomerTransactions() {
  const response = await api.get('/customer/transactions');
  return response.data;
}

export async function submitCustomerTopUp(cardNumber, amount) {
  const response = await api.post('/customer/topup', {
    cardNumber,
    amount: Number(amount),
  });
  return response.data;
}

export async function submitCustomerWithdraw(cardNumber, amount, pin) {
  // Never store PIN beyond this request payload; backend validates card & PIN
  const response = await api.post('/customer/withdraw', {
    cardNumber,
    amount: Number(amount),
    pin,
  });
  return response.data;
}
