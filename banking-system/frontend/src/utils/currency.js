const inrFormatter = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

/**
 * Formats a numeric amount in Indian Rupees (INR) using Indian numbering
 * (e.g., ₹1,00,000.00).
 */
export function formatCurrency(value) {
  const num = Number(value ?? 0);
  if (Number.isNaN(num)) {
    return inrFormatter.format(0);
  }
  return inrFormatter.format(num);
}
