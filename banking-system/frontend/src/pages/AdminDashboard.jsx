import { useCallback, useEffect, useMemo, useState } from 'react';
import { StatusBadge, TypeBadge } from '../components/StatusBadge';
import AdminLayout from '../layouts/AdminLayout';
import { fetchAdminTransactions } from '../services/adminService';

function formatCurrency(value) {
  const num = Number(value ?? 0);
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
  }).format(num);
}

function formatDateTime(isoString) {
  if (!isoString) return '—';
  const date = new Date(isoString);
  return Number.isNaN(date.getTime()) ? isoString : date.toLocaleString();
}

export default function AdminDashboard() {
  const [transactions, setTransactions] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Filter states
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [typeFilter, setTypeFilter] = useState('ALL');
  const [dateFilter, setDateFilter] = useState('');
  const [searchTerm, setSearchTerm] = useState('');

  // Pagination states
  const [currentPage, setCurrentPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);

  const loadTransactions = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await fetchAdminTransactions();
      setTransactions(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(err.userMessage || 'Failed to load transactions.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadTransactions();
  }, [loadTransactions]);

  // Calculate statistics strictly from actual backend transaction records
  const stats = useMemo(() => {
    let successful = 0;
    let declined = 0;
    let totalWithdrawAmount = 0;
    let totalTopUpAmount = 0;

    for (const tx of transactions) {
      const status = (tx.status || '').toUpperCase();
      const type = (tx.type || '').toUpperCase();
      const amount = Number(tx.amount ?? 0);

      if (status === 'SUCCESS') {
        successful += 1;
        if (type === 'WITHDRAW') {
          totalWithdrawAmount += amount;
        } else if (type === 'TOPUP') {
          totalTopUpAmount += amount;
        }
      } else if (status === 'DECLINED') {
        declined += 1;
      }
    }

    return {
      total: transactions.length,
      successful,
      declined,
      totalWithdrawAmount,
      totalTopUpAmount,
    };
  }, [transactions]);

  // Apply frontend filters
  const filteredTransactions = useMemo(() => {
    const query = searchTerm.trim().toLowerCase();

    return transactions.filter((tx) => {
      if (statusFilter !== 'ALL' && (tx.status || '').toUpperCase() !== statusFilter) {
        return false;
      }
      if (typeFilter !== 'ALL' && (tx.type || '').toUpperCase() !== typeFilter) {
        return false;
      }
      if (dateFilter && tx.timestamp) {
        const txDate = String(tx.timestamp).slice(0, 10);
        if (txDate !== dateFilter) {
          return false;
        }
      }
      if (query) {
        const idStr = String(tx.id ?? '');
        const masked = String(tx.maskedCardNumber ?? '').toLowerCase();
        if (!idStr.includes(query) && !masked.includes(query)) {
          return false;
        }
      }
      return true;
    });
  }, [transactions, statusFilter, typeFilter, dateFilter, searchTerm]);

  // Reset to page 1 when filters change
  useEffect(() => {
    setCurrentPage(1);
  }, [statusFilter, typeFilter, dateFilter, searchTerm, pageSize]);

  const totalPages = Math.max(1, Math.ceil(filteredTransactions.length / pageSize));
  const paginatedTransactions = useMemo(() => {
    const start = (currentPage - 1) * pageSize;
    return filteredTransactions.slice(start, start + pageSize);
  }, [filteredTransactions, currentPage, pageSize]);

  const resetFilters = () => {
    setStatusFilter('ALL');
    setTypeFilter('ALL');
    setDateFilter('');
    setSearchTerm('');
  };

  return (
    <AdminLayout>
      <div className="dashboard-stack">
        {/* Header */}
        <div className="section-header-row">
          <div>
            <p className="eyebrow">Operations Monitoring</p>
            <h2 className="section-heading">Super Admin Transaction Overview</h2>
          </div>
          <button
            type="button"
            className="btn btn-secondary"
            onClick={loadTransactions}
            disabled={loading}
          >
            {loading ? 'Refreshing...' : 'Refresh Data'}
          </button>
        </div>

        {/* Overview Statistics */}
        <section className="stats-grid">
          <div className="stat-card">
            <span className="metric-label">Total Transactions</span>
            <span className="metric-value">{stats.total}</span>
          </div>
          <div className="stat-card stat-card-success">
            <span className="metric-label">Successful</span>
            <span className="metric-value">{stats.successful}</span>
          </div>
          <div className="stat-card stat-card-declined">
            <span className="metric-label">Declined</span>
            <span className="metric-value">{stats.declined}</span>
          </div>
          <div className="stat-card">
            <span className="metric-label">Total Withdrawals (Success)</span>
            <span className="metric-value">{formatCurrency(stats.totalWithdrawAmount)}</span>
          </div>
          <div className="stat-card">
            <span className="metric-label">Total Top-Ups (Success)</span>
            <span className="metric-value">{formatCurrency(stats.totalTopUpAmount)}</span>
          </div>
        </section>

        {/* Filters & Table */}
        <section className="card">
          <div className="filters-bar">
            <div className="form-group">
              <label htmlFor="admin-search">Search ID / Masked Card</label>
              <input
                id="admin-search"
                type="text"
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                placeholder="e.g. 12 or 1234"
              />
            </div>

            <div className="form-group">
              <label htmlFor="admin-status">Status</label>
              <select
                id="admin-status"
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value)}
              >
                <option value="ALL">All Statuses</option>
                <option value="SUCCESS">SUCCESS</option>
                <option value="DECLINED">DECLINED</option>
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="admin-type">Type</label>
              <select
                id="admin-type"
                value={typeFilter}
                onChange={(e) => setTypeFilter(e.target.value)}
              >
                <option value="ALL">All Types</option>
                <option value="WITHDRAW">WITHDRAW</option>
                <option value="TOPUP">TOPUP</option>
              </select>
            </div>

            <div className="form-group">
              <label htmlFor="admin-date">Date</label>
              <input
                id="admin-date"
                type="date"
                value={dateFilter}
                onChange={(e) => setDateFilter(e.target.value)}
              />
            </div>

            <div className="filter-reset-wrap">
              <button type="button" className="btn btn-secondary" onClick={resetFilters}>
                Clear Filters
              </button>
            </div>
          </div>

          {error && <div className="alert alert-error">{error}</div>}

          {loading ? (
            <div className="state-box">Loading transaction records...</div>
          ) : filteredTransactions.length === 0 ? (
            <div className="state-box">No transactions match the selected filters.</div>
          ) : (
            <>
              <div className="table-responsive">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>Masked Card</th>
                      <th>Type</th>
                      <th>Amount</th>
                      <th>Status</th>
                      <th>Reason</th>
                      <th>Timestamp</th>
                    </tr>
                  </thead>
                  <tbody>
                    {paginatedTransactions.map((tx) => (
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
                        <td>{tx.reason || '—'}</td>
                        <td>{formatDateTime(tx.timestamp)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="pagination-bar">
                <div className="pagination-info">
                  Showing {paginatedTransactions.length} of {filteredTransactions.length} records
                </div>
                <div className="pagination-controls">
                  <label htmlFor="page-size" className="sr-only">
                    Rows per page
                  </label>
                  <select
                    id="page-size"
                    value={pageSize}
                    onChange={(e) => setPageSize(Number(e.target.value))}
                  >
                    <option value={10}>10 / page</option>
                    <option value={20}>20 / page</option>
                    <option value={50}>50 / page</option>
                  </select>

                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => setCurrentPage((p) => Math.max(1, p - 1))}
                    disabled={currentPage <= 1}
                  >
                    Previous
                  </button>
                  <span className="page-indicator">
                    Page {currentPage} of {totalPages}
                  </span>
                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => setCurrentPage((p) => Math.min(totalPages, p + 1))}
                    disabled={currentPage >= totalPages}
                  >
                    Next
                  </button>
                </div>
              </div>
            </>
          )}
        </section>
      </div>
    </AdminLayout>
  );
}
