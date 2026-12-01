export function StatusBadge({ status }) {
  const normalized = (status || '').toUpperCase();
  const variant = normalized === 'SUCCESS' ? 'badge-success' : 'badge-declined';
  return <span className={`badge ${variant}`}>{normalized}</span>;
}

export function TypeBadge({ type }) {
  const normalized = (type || '').toUpperCase();
  const variant = normalized === 'TOPUP' ? 'badge-topup' : 'badge-withdraw';
  return <span className={`badge ${variant}`}>{normalized}</span>;
}
