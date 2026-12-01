import { useCallback, useEffect, useState } from 'react';
import ConfirmModal from '../components/ConfirmModal';
import { StatusBadge, TypeBadge } from '../components/StatusBadge';
import { useAuth } from '../context/AuthContext';
import CustomerLayout from '../layouts/CustomerLayout';
import {
  fetchCustomerBalance,
  fetchCustomerTransactions,
  submitCustomerTopUp,
  submitCustomerWithdraw,
} from '../services/customerService';
import { formatCurrency } from '../utils/currency';
import {
  CUSTOMER_MESSAGES,
  GLOBAL_MESSAGES,
  mapTransactionDeclineToMessage,
} from '../utils/messages';

function formatDateTime(isoString) {
  if (!isoString) return '—';
  const date = new Date(isoString);
  return Number.isNaN(date.getTime()) ? isoString : date.toLocaleString();
}

function maskCardForDisplay(cardNumber) {
  if (!cardNumber || cardNumber.length < 4) return '****';
  return `**** **** **** ${cardNumber.slice(-4)}`;
}

export default function CustomerDashboard() {
  const { user } = useAuth();

  const [account, setAccount] = useState(null);
  const [balanceLoading, setBalanceLoading] = useState(true);
  const [balanceError, setBalanceError] = useState('');

  const [transactions, setTransactions] = useState([]);
  const [txLoading, setTxLoading] = useState(true);
  const [txError, setTxError] = useState('');

  // Top-up form state
  const [topUpCardNumber, setTopUpCardNumber] = useState('');
  const [topUpAmount, setTopUpAmount] = useState('');
  const [topUpErrors, setTopUpErrors] = useState({});

  // Withdraw form state (PIN is cleared immediately after submission)
  const [withdrawCardNumber, setWithdrawCardNumber] = useState('');
  const [withdrawAmount, setWithdrawAmount] = useState('');
  const [withdrawPin, setWithdrawPin] = useState('');
  const [withdrawErrors, setWithdrawErrors] = useState({});

  // Confirmation modal & transaction result feedback
  const [pendingAction, setPendingAction] = useState(null); // { type: 'TOPUP' | 'WITHDRAW', cardNumber: string, amount: number }
  const [isProcessing, setIsProcessing] = useState(false);
  const [actionBanner, setActionBanner] = useState(null); // { kind: 'success' | 'warning' | 'error' | 'info', text: string }

  const loadBalance = useCallback(async () => {
    setBalanceLoading(true);
    setBalanceError('');
    try {
      const data = await fetchCustomerBalance();
      setAccount(data);
    } catch (err) {
      setBalanceError(err.userMessage || CUSTOMER_MESSAGES.BALANCE_LOAD_FAILURE);
    } finally {
      setBalanceLoading(false);
    }
  }, []);

  const loadTransactions = useCallback(async () => {
    setTxLoading(true);
    setTxError('');
    try {
      const data = await fetchCustomerTransactions();
      setTransactions(Array.isArray(data) ? data : []);
    } catch (err) {
      setTxError(err.userMessage || CUSTOMER_MESSAGES.TRANSACTIONS_LOAD_FAILURE);
    } finally {
      setTxLoading(false);
    }
  }, []);

  useEffect(() => {
    loadBalance();
    loadTransactions();
  }, [loadBalance, loadTransactions]);

  const handleNumericCardChange = (setter, errorSetter) => (e) => {
    const digitsOnly = e.target.value.replace(/\D/g, '').slice(0, 16);
    setter(digitsOnly);
    errorSetter((prev) => (prev.cardNumber ? { ...prev, cardNumber: '' } : prev));
  };

  const handleTopUpSubmit = (e) => {
    e.preventDefault();
    if (isProcessing) {
      setActionBanner({ kind: 'warning', text: GLOBAL_MESSAGES.DUPLICATE_SUBMISSION });
      return;
    }

    setTopUpErrors({});
    setActionBanner(null);

    const errors = {};
    if (!topUpCardNumber || topUpCardNumber.length !== 16) {
      errors.cardNumber = CUSTOMER_MESSAGES.INVALID_CARD;
    }

    const parsed = Number(topUpAmount);
    if (!topUpAmount || Number.isNaN(parsed) || parsed <= 0) {
      errors.amount = CUSTOMER_MESSAGES.INVALID_AMOUNT;
    }

    if (Object.keys(errors).length > 0) {
      setTopUpErrors(errors);
      return;
    }

    setPendingAction({ type: 'TOPUP', cardNumber: topUpCardNumber, amount: parsed });
  };

  const handleWithdrawSubmit = (e) => {
    e.preventDefault();
    if (isProcessing) {
      setActionBanner({ kind: 'warning', text: GLOBAL_MESSAGES.DUPLICATE_SUBMISSION });
      return;
    }

    setWithdrawErrors({});
    setActionBanner(null);

    const errors = {};
    if (!withdrawCardNumber || withdrawCardNumber.length !== 16) {
      errors.cardNumber = CUSTOMER_MESSAGES.INVALID_CARD;
    }

    const parsed = Number(withdrawAmount);
    if (!withdrawAmount || Number.isNaN(parsed) || parsed <= 0) {
      errors.amount = CUSTOMER_MESSAGES.INVALID_AMOUNT;
    }

    if (!withdrawPin || withdrawPin.length !== 4) {
      errors.pin = CUSTOMER_MESSAGES.INVALID_PIN;
    }

    if (Object.keys(errors).length > 0) {
      setWithdrawErrors(errors);
      return;
    }

    setPendingAction({ type: 'WITHDRAW', cardNumber: withdrawCardNumber, amount: parsed });
  };

  const handleConfirmAction = async () => {
    if (!pendingAction) return;
    if (isProcessing) {
      setActionBanner({ kind: 'warning', text: GLOBAL_MESSAGES.DUPLICATE_SUBMISSION });
      return;
    }

    setIsProcessing(true);
    setActionBanner(null);

    try {
      if (pendingAction.type === 'TOPUP') {
        const result = await submitCustomerTopUp(pendingAction.cardNumber, pendingAction.amount);
        if (result.status === 'SUCCESS') {
          setActionBanner({
            kind: 'success',
            text: CUSTOMER_MESSAGES.TOPUP_SUCCESS(result.amount ?? pendingAction.amount),
          });
          setTopUpCardNumber('');
          setTopUpAmount('');
        } else {
          setActionBanner({
            kind: 'warning',
            text: mapTransactionDeclineToMessage(result),
          });
        }
      } else {
        const pinToSubmit = withdrawPin;
        // Clear PIN immediately so it is never retained beyond the request
        setWithdrawPin('');
        const result = await submitCustomerWithdraw(
          pendingAction.cardNumber,
          pendingAction.amount,
          pinToSubmit
        );
        if (result.status === 'SUCCESS') {
          setActionBanner({
            kind: 'success',
            text: CUSTOMER_MESSAGES.WITHDRAW_SUCCESS(result.amount ?? pendingAction.amount),
          });
          setWithdrawCardNumber('');
          setWithdrawAmount('');
        } else {
          setActionBanner({
            kind: 'warning',
            text: mapTransactionDeclineToMessage(result),
          });
        }
      }

      await Promise.all([loadBalance(), loadTransactions()]);
    } catch (err) {
      if (pendingAction.type === 'WITHDRAW') {
        setWithdrawPin('');
      }
      setActionBanner({
        kind: 'error',
        text: err.userMessage || CUSTOMER_MESSAGES.PROCESSING_FAILURE,
      });
    } finally {
      setIsProcessing(false);
      setPendingAction(null);
    }
  };

  const handleCancelModal = () => {
    if (isProcessing) return;
    setPendingAction(null);
  };

  return (
    <CustomerLayout>
      <div className="dashboard-stack">
        {/* Account Overview */}
        <section className="card overview-card">
          <div className="overview-header">
            <div>
              <p className="eyebrow">Account Overview</p>
              <h2 className="section-heading">Welcome back, {user?.username}</h2>
            </div>
            <button
              type="button"
              className="btn btn-secondary"
              onClick={loadBalance}
              disabled={balanceLoading}
            >
              {balanceLoading ? 'Refreshing...' : 'Refresh Balance'}
            </button>
          </div>

          {balanceError ? (
            <div className="alert alert-error">{balanceError}</div>
          ) : (
            <div className="overview-grid">
              <div className="metric-box">
                <span className="metric-label">Available Balance</span>
                <span className="metric-value metric-value-lg">
                  {balanceLoading ? 'Loading...' : formatCurrency(account?.balance)}
                </span>
              </div>
            </div>
          )}
        </section>

        {actionBanner && (
          <div
            className={`alert ${
              actionBanner.kind === 'success'
                ? 'alert-success'
                : actionBanner.kind === 'warning'
                ? 'alert-warning'
                : actionBanner.kind === 'info'
                ? 'alert-info'
                : 'alert-error'
            }`}
            role="status"
          >
            {actionBanner.text}
          </div>
        )}

        {/* Account Actions: Top-Up and Withdraw */}
        <section className="actions-grid">
          {/* Top-Up Form */}
          <div className="card">
            <h3 className="card-title">Top-Up Card</h3>
            <p className="card-subtitle">Enter your 16-digit card number and amount in INR to add funds.</p>

            <form onSubmit={handleTopUpSubmit} className="stack-form" noValidate>
              <div className="form-group">
                <label htmlFor="topup-card-number">Card Number</label>
                <input
                  id="topup-card-number"
                  type="text"
                  inputMode="numeric"
                  maxLength={16}
                  className={topUpErrors.cardNumber ? 'input-error' : ''}
                  value={topUpCardNumber}
                  onChange={handleNumericCardChange(setTopUpCardNumber, setTopUpErrors)}
                  placeholder="Enter 16-digit card number"
                  autoComplete="off"
                  aria-invalid={Boolean(topUpErrors.cardNumber)}
                  disabled={isProcessing}
                />
                {topUpErrors.cardNumber && (
                  <span className="field-error">{topUpErrors.cardNumber}</span>
                )}
              </div>

              <div className="form-group">
                <label htmlFor="topup-amount">Amount (INR)</label>
                <input
                  id="topup-amount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  className={topUpErrors.amount ? 'input-error' : ''}
                  value={topUpAmount}
                  onChange={(e) => {
                    setTopUpAmount(e.target.value);
                    if (topUpErrors.amount) setTopUpErrors((prev) => ({ ...prev, amount: '' }));
                  }}
                  placeholder="e.g. 500.00"
                  aria-invalid={Boolean(topUpErrors.amount)}
                  disabled={isProcessing}
                />
                {topUpErrors.amount && <span className="field-error">{topUpErrors.amount}</span>}
              </div>

              <button type="submit" className="btn btn-primary" disabled={isProcessing}>
                {isProcessing ? 'Processing...' : 'Top-Up Funds'}
              </button>
            </form>
          </div>

          {/* Withdraw Form */}
          <div className="card">
            <h3 className="card-title">Withdraw Funds</h3>
            <p className="card-subtitle">Enter your 16-digit card number, amount in INR, and 4-digit PIN.</p>

            <form onSubmit={handleWithdrawSubmit} className="stack-form" noValidate>
              <div className="form-group">
                <label htmlFor="withdraw-card-number">Card Number</label>
                <input
                  id="withdraw-card-number"
                  type="text"
                  inputMode="numeric"
                  maxLength={16}
                  className={withdrawErrors.cardNumber ? 'input-error' : ''}
                  value={withdrawCardNumber}
                  onChange={handleNumericCardChange(setWithdrawCardNumber, setWithdrawErrors)}
                  placeholder="Enter 16-digit card number"
                  autoComplete="off"
                  aria-invalid={Boolean(withdrawErrors.cardNumber)}
                  disabled={isProcessing}
                />
                {withdrawErrors.cardNumber && (
                  <span className="field-error">{withdrawErrors.cardNumber}</span>
                )}
              </div>

              <div className="form-group">
                <label htmlFor="withdraw-amount">Amount (INR)</label>
                <input
                  id="withdraw-amount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  className={withdrawErrors.amount ? 'input-error' : ''}
                  value={withdrawAmount}
                  onChange={(e) => {
                    setWithdrawAmount(e.target.value);
                    if (withdrawErrors.amount) setWithdrawErrors((prev) => ({ ...prev, amount: '' }));
                  }}
                  placeholder="e.g. 250.00"
                  aria-invalid={Boolean(withdrawErrors.amount)}
                  disabled={isProcessing}
                />
                {withdrawErrors.amount && (
                  <span className="field-error">{withdrawErrors.amount}</span>
                )}
              </div>

              <div className="form-group">
                <label htmlFor="withdraw-pin">Card PIN</label>
                <input
                  id="withdraw-pin"
                  type="password"
                  inputMode="numeric"
                  maxLength={4}
                  className={withdrawErrors.pin ? 'input-error' : ''}
                  value={withdrawPin}
                  onChange={(e) => {
                    setWithdrawPin(e.target.value.replace(/\D/g, '').slice(0, 4));
                    if (withdrawErrors.pin) setWithdrawErrors((prev) => ({ ...prev, pin: '' }));
                  }}
                  placeholder="Enter 4-digit PIN"
                  autoComplete="off"
                  aria-invalid={Boolean(withdrawErrors.pin)}
                  disabled={isProcessing}
                />
                {withdrawErrors.pin && <span className="field-error">{withdrawErrors.pin}</span>}
              </div>

              <button type="submit" className="btn btn-dark" disabled={isProcessing}>
                {isProcessing ? 'Processing...' : 'Withdraw Funds'}
              </button>
            </form>
          </div>
        </section>

        {/* Transaction History */}
        <section className="card">
          <div className="section-header-row">
            <div>
              <h3 className="card-title">Transaction History</h3>
              <p className="card-subtitle">All top-ups and withdrawals on your account.</p>
            </div>
            <button
              type="button"
              className="btn btn-secondary"
              onClick={loadTransactions}
              disabled={txLoading}
            >
              {txLoading ? 'Loading...' : 'Refresh History'}
            </button>
          </div>

          {txError && <div className="alert alert-error">{txError}</div>}

          {txLoading ? (
            <div className="state-box">Loading transactions...</div>
          ) : transactions.length === 0 ? (
            <div className="state-box">{CUSTOMER_MESSAGES.EMPTY_TRANSACTIONS}</div>
          ) : (
            <div className="table-responsive">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Card</th>
                    <th>Type</th>
                    <th>Amount</th>
                    <th>Status</th>
                    <th>Date &amp; Time</th>
                    <th>Reason</th>
                  </tr>
                </thead>
                <tbody>
                  {transactions.map((tx) => (
                    <tr key={tx.id}>
                      <td className="mono-text">#{tx.id}</td>
                      <td className="mono-text">{tx.maskedCardNumber || '****'}</td>
                      <td>
                        <TypeBadge type={tx.type} />
                      </td>
                      <td className="amount-cell">{formatCurrency(tx.amount)}</td>
                      <td>
                        <StatusBadge status={tx.status} />
                      </td>
                      <td>{formatDateTime(tx.timestamp)}</td>
                      <td>{tx.reason || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>

      <ConfirmModal
        isOpen={Boolean(pendingAction)}
        title={pendingAction?.type === 'TOPUP' ? 'Confirm Top-Up' : 'Confirm Withdrawal'}
        message={
          pendingAction?.type === 'TOPUP'
            ? `Are you sure you want to top up ${formatCurrency(pendingAction?.amount)} to card ${maskCardForDisplay(pendingAction?.cardNumber)}?`
            : `Are you sure you want to withdraw ${formatCurrency(pendingAction?.amount)} from card ${maskCardForDisplay(pendingAction?.cardNumber)}?`
        }
        confirmLabel={pendingAction?.type === 'TOPUP' ? 'Confirm Top-Up' : 'Confirm Withdrawal'}
        isLoading={isProcessing}
        onConfirm={handleConfirmAction}
        onCancel={handleCancelModal}
      />
    </CustomerLayout>
  );
}
