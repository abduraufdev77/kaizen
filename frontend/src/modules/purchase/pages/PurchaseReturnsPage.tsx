import { useNavigate } from 'react-router-dom';
import { date, money, quantity, today } from '../../../lib/format';
import { __ } from '../../../lib/i18n';
import { route } from '../../../lib/routes';
import { useLoad } from '../../../lib/useLoad';
import { ControlPanel } from '../../../ui/ControlPanel';
import { EmptyState } from '../../../ui/EmptyState';
import { listSheet } from '../../../ui/export';
import { ListView, type Column } from '../../../ui/ListView';
import { useSearch } from '../../../ui/search';
import { purchaseApi } from '../api';
import type { PurchaseReturn } from '../types';

const products = (r: PurchaseReturn) => r.lines.map((l) => `${l.productName} × ${quantity(l.quantity)}`).join(', ');

const COLUMNS: readonly Column<PurchaseReturn>[] = [
  { key: 'number', label: __('Number'), render: (r) => <span className="font-medium">{r.number}</span>, sortValue: (r) => r.number },
  { key: 'order', label: __('Purchase order'), render: (r) => r.orderNumber, sortValue: (r) => r.orderNumber },
  { key: 'vendor', label: __('Vendor'), render: (r) => r.supplierName, sortValue: (r) => r.supplierName },
  { key: 'date', label: __('Date'), render: (r) => date(r.date), sortValue: (r) => r.date, exportValue: (r) => r.date },
  { key: 'products', label: __('Products'), render: products, className: 'text-gray-500', exportValue: products },
  { key: 'reason', label: __('Reason'), render: (r) => r.reason, className: 'text-gray-500' },
  { key: 'total', label: __('Total'), align: 'right', render: (r) => money(r.total), sortValue: (r) => r.total, sum: (r) => r.total, formatSum: money },
];

export function PurchaseReturnsPage() {
  const navigate = useNavigate();
  const { data: returns, loading } = useLoad(purchaseApi.returns, []);
  const search = useSearch(returns, {
    text: (r) => [r.number, r.orderNumber, r.supplierName, r.reason],
    groupBys: [
      { key: 'vendor', label: __('Vendor'), value: (r) => r.supplierName },
      { key: 'month', label: __('Month'), value: (r) => r.date.slice(0, 7) },
    ],
  });

  return (
    <>
      <ControlPanel
        breadcrumbs={[{ label: __('Vendor returns') }]}
        exportData={() => ({ fileName: `vendor-returns_${today()}`, sheets: [listSheet(__('Vendor returns'), COLUMNS, search.results)] })}
        search={search}
      />
      <ListView
        rows={search.results}
        columns={COLUMNS}
        rowKey={(r) => r.id}
        loading={loading}
        groupBy={search.groupBy}
        onOpen={(r) => navigate(route('purchase.orders.show', { id: r.orderId }))}
        empty={<EmptyState title={__('No vendor returns')} hint={__('Open a received purchase order and click "Return goods" to send products back. They leave stock and the amount owed to the vendor is reduced.')} />}
      />
    </>
  );
}
