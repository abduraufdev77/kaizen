import { money, today } from '../../../lib/format';
import { __ } from '../../../lib/i18n';
import { useLoad } from '../../../lib/useLoad';
import { ControlPanel } from '../../../ui/ControlPanel';
import { EmptyState, Page, StatCard } from '../../../ui/EmptyState';
import { listSheet } from '../../../ui/export';
import { ListView, type Column } from '../../../ui/ListView';
import { useSearch } from '../../../ui/search';
import { salesApi } from '../api';
import type { ReceivablesAgingRow } from '../types';

const amount = (key: string, label: string, value: (r: ReceivablesAgingRow) => number): Column<ReceivablesAgingRow> => ({
  key, label, align: 'right', render: (r) => money(value(r)), sortValue: value, sum: value, formatSum: money,
});

const COLUMNS: readonly Column<ReceivablesAgingRow>[] = [
  { key: 'customer', label: __('Customer'), render: (r) => r.customer, sortValue: (r) => r.customer, className: 'font-medium' },
  amount('notDue', __('Not due'), (r) => r.notDue),
  amount('days1To30', __('1–30 days'), (r) => r.days1To30),
  amount('days31To60', __('31–60 days'), (r) => r.days31To60),
  amount('days61To90', __('61–90 days'), (r) => r.days61To90),
  amount('over90', __('Over 90 days'), (r) => r.over90),
  amount('total', __('Total'), (r) => r.total),
  amount('credit', __('Credit'), (r) => r.credit),
  amount('net', __('Net'), (r) => r.net),
];

const overdue = (r: ReceivablesAgingRow) => r.total - r.notDue;

export function ReceivablesAgingPage() {
  const { data: rows, loading, error } = useLoad(salesApi.receivablesAging, []);
  const search = useSearch(rows, {
    text: (r) => [r.customer],
    filters: [{ key: 'overdue', group: 'due', label: __('Overdue'), test: (r) => overdue(r) > 0 }],
  });
  const sum = (value: (r: ReceivablesAgingRow) => number) => search.results.reduce((total, r) => total + value(r), 0);
  const overdueTotal = sum(overdue);

  if (error !== null) return <p className="p-6 text-red-600" role="alert">{error}</p>;

  return (
    <>
      <ControlPanel
        breadcrumbs={[{ label: __('Receivables aging') }]}
        exportData={() => ({ fileName: `receivables-aging_${today()}`, sheets: [listSheet(__('Receivables aging'), COLUMNS, search.results)] })}
        search={search}
      />
      <Page>
        <div className="grid gap-3 sm:grid-cols-3">
          <StatCard label={__('Open invoices')} value={money(sum((r) => r.total))} />
          <StatCard label={__('Overdue')} value={money(overdueTotal)} tone={overdueTotal > 0 ? 'danger' : 'default'} />
          <StatCard label={__('Net owed')} value={money(sum((r) => r.net))} hint={__('Open invoices minus advances and other customer credit')} />
        </div>
        <div className="card p-0">
          <ListView
            rows={search.results}
            columns={COLUMNS}
            rowKey={(r) => r.customerId}
            loading={loading}
            empty={rows.length === 0 && <EmptyState title={__('Nothing to collect')} hint={__('Customers appear here when they have unpaid invoices or credit.')} />}
          />
        </div>
      </Page>
    </>
  );
}
