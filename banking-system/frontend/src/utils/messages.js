import { formatCurrency } from './currency.js';

export const CUSTOMER_MESSAGES = {
  INVALID_CARD: 'Please enter a valid 16-digit card number.',
  UNSUPPORTED_CARD: 'This card is not supported. Please use a supported card.',
  CARD_UNAUTHORIZED:
    'The entered card is not authorized for this account. Please verify your card details and try again.',
  INCORRECT_PIN: 'Incorrect card PIN. Please try again.',
  INSUFFICIENT_BALANCE: 'Insufficient balance. Please enter a lower amount.',
  INVALID_AMOUNT: 'Please enter a valid amount.',
  INVALID_PIN: 'Please enter a valid 4-digit card PIN.',
  TOPUP_SUCCESS: (amount) =>
    `Your top-up of ${formatCurrency(amount)} has been completed successfully.`,
  WITHDRAW_SUCCESS: (amount) =>
    `Your withdrawal of ${formatCurrency(amount)} has been completed successfully.`,
  PROCESSING_FAILURE: 'Your transaction could not be processed. Please try again later.',
  SESSION_EXPIRED: 'Your session has expired. Please log in again.',
  EMPTY_TRANSACTIONS: 'No transactions found yet. Your transactions will appear here.',
  BALANCE_LOAD_FAILURE: 'Unable to load your account balance. Please try again later.',
  TRANSACTIONS_LOAD_FAILURE: 'Unable to load your transaction history. Please try again later.',
};

export const GLOBAL_MESSAGES = {
  NETWORK_ERROR: 'Unable to connect to the server. Check your internet connection and try again.',
  SERVER_UNAVAILABLE: 'Banking services are temporarily unavailable. Please try again later.',
  REQUEST_TIMEOUT: 'The request timed out. Please check your transaction history before retrying.',
  DUPLICATE_SUBMISSION: 'Your request is already being processed. Please wait.',
  INVALID_CREDENTIALS: 'Invalid username or password. Please try again.',
  LOGIN_REQUIRED_FIELDS: 'Please enter both username and password.',
  ACCESS_DENIED: 'You do not have permission to perform this action.',
};

const CUSTOMER_ERROR_CODE_MAP = {
  INVALID_CARD_FORMAT: CUSTOMER_MESSAGES.INVALID_CARD,
  INVALID_CARD: CUSTOMER_MESSAGES.INVALID_CARD,
  CARD_NOT_SUPPORTED: CUSTOMER_MESSAGES.UNSUPPORTED_CARD,
  CARD_UNAUTHORIZED: CUSTOMER_MESSAGES.CARD_UNAUTHORIZED,
  INCORRECT_PIN: CUSTOMER_MESSAGES.INCORRECT_PIN,
  INSUFFICIENT_BALANCE: CUSTOMER_MESSAGES.INSUFFICIENT_BALANCE,
  INVALID_AMOUNT: CUSTOMER_MESSAGES.INVALID_AMOUNT,
  GATEWAY_VALIDATION_FAILED: CUSTOMER_MESSAGES.PROCESSING_FAILURE,
  BANKING_PROCESSING_FAILURE: GLOBAL_MESSAGES.SERVER_UNAVAILABLE,
  INTERNAL_ERROR: CUSTOMER_MESSAGES.PROCESSING_FAILURE,
  SESSION_EXPIRED: CUSTOMER_MESSAGES.SESSION_EXPIRED,
  AUTH_INVALID: CUSTOMER_MESSAGES.SESSION_EXPIRED,
  AUTH_REQUIRED: CUSTOMER_MESSAGES.SESSION_EXPIRED,
  INVALID_CREDENTIALS: GLOBAL_MESSAGES.INVALID_CREDENTIALS,
  ACCESS_DENIED: GLOBAL_MESSAGES.ACCESS_DENIED,
};

const ADMIN_REASON_MAP = {
  'Insufficient balance': 'Insufficient balance.',
  'Insufficient balance.': 'Insufficient balance.',
  'Incorrect PIN': 'Incorrect card PIN.',
  'Incorrect card PIN.': 'Incorrect card PIN.',
  'Card range not supported': 'Unsupported card.',
  'Unsupported card.': 'Unsupported card.',
  'You are not authorized to use this card': 'Card not authorized for this account.',
  'Card not authorized for this account.': 'Card not authorized for this account.',
  'Amount must be greater than zero': 'Invalid transaction amount.',
  'Invalid transaction amount.': 'Invalid transaction amount.',
  'Transaction gateway validation failed.': 'Transaction gateway validation failed.',
  'Banking system processing failure.': 'Banking system processing failure.',
  'Internal processing error.': 'Internal processing error.',
  'Invalid card number': 'Invalid card number.',
  'Invalid card number.': 'Invalid card number.',
  'Top-up successful': 'Top-up completed successfully.',
  'Top-up completed successfully.': 'Top-up completed successfully.',
  'Withdrawal successful': 'Withdrawal completed successfully.',
  'Withdrawal completed successfully.': 'Withdrawal completed successfully.',
};

/**
 * Maps an Axios/network/API error to a safe, standardized user-facing message.
 * Never exposes raw server/database exceptions or stack traces.
 */
export function mapApiErrorToMessage(error) {
  if (!error) {
    return CUSTOMER_MESSAGES.PROCESSING_FAILURE;
  }

  const status = error.response?.status;
  const requestUrl = error.config?.url || '';
  const errorCode = error.response?.data?.errorCode;

  if (error.code === 'ECONNABORTED' || status === 408 || status === 504) {
    return GLOBAL_MESSAGES.REQUEST_TIMEOUT;
  }

  if (!error.response || error.code === 'ERR_NETWORK') {
    return GLOBAL_MESSAGES.NETWORK_ERROR;
  }

  if (status === 502 || status === 503) {
    return GLOBAL_MESSAGES.SERVER_UNAVAILABLE;
  }

  if (status >= 500) {
    return CUSTOMER_MESSAGES.PROCESSING_FAILURE;
  }

  if (status === 401) {
    if (requestUrl.includes('/auth/login')) {
      return GLOBAL_MESSAGES.INVALID_CREDENTIALS;
    }
    return CUSTOMER_MESSAGES.SESSION_EXPIRED;
  }

  if (errorCode && CUSTOMER_ERROR_CODE_MAP[errorCode]) {
    return CUSTOMER_ERROR_CODE_MAP[errorCode];
  }

  if (status === 403) {
    const backendMessage = (error.response?.data?.message || '').toLowerCase();
    if (
      backendMessage.includes('card') ||
      backendMessage.includes('authorized') ||
      requestUrl.includes('/customer/topup') ||
      requestUrl.includes('/customer/withdraw')
    ) {
      return CUSTOMER_MESSAGES.CARD_UNAUTHORIZED;
    }
    return GLOBAL_MESSAGES.ACCESS_DENIED;
  }

  return CUSTOMER_MESSAGES.PROCESSING_FAILURE;
}

/**
 * Maps a DECLINED transaction BankingResponse to a standardized customer-facing message.
 */
export function mapTransactionDeclineToMessage(result) {
  const errorCode = result?.errorCode;
  if (errorCode && CUSTOMER_ERROR_CODE_MAP[errorCode]) {
    return CUSTOMER_ERROR_CODE_MAP[errorCode];
  }

  const msg = (result?.message || '').toLowerCase();
  if (msg.includes('unsupported') || msg.includes('range')) {
    return CUSTOMER_MESSAGES.UNSUPPORTED_CARD;
  }
  if (msg.includes('authorized')) {
    return CUSTOMER_MESSAGES.CARD_UNAUTHORIZED;
  }
  if (msg.includes('pin')) {
    return CUSTOMER_MESSAGES.INCORRECT_PIN;
  }
  if (msg.includes('insufficient')) {
    return CUSTOMER_MESSAGES.INSUFFICIENT_BALANCE;
  }
  if (msg.includes('card')) {
    return CUSTOMER_MESSAGES.INVALID_CARD;
  }

  return CUSTOMER_MESSAGES.PROCESSING_FAILURE;
}

/**
 * Normalizes transaction reason text for Super Admin reporting.
 */
export function formatAdminReason(reason) {
  if (!reason) return '—';
  return ADMIN_REASON_MAP[reason] || reason;
}
