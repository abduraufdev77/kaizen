import { useState } from 'react';
import { money, quantity, today } from '../../../lib/format';
import { __ } from '../../../lib/i18n';
import { Dialog } from '../../../ui/Dialog';
import { useToast } from '../../../ui/Toast';
import { purchaseApi } from '../api';
import type { PurchaseOrder, PurchaseOrderLine } from '../types';

interface Props {
  order: PurchaseOrder;
  onClose: () => void;
  onDone: () => void;
}

interface ProductRow {
  productId: number;
  productName: string;
  unit: string;
  returnable: number;
  lines: PurchaseOrderLine[];
}

/** One row per product: the backend takes a product's quantity from its order lines in order, so the dialog does too. */
const byProduct = (lines: PurchaseOrderLine[]): ProductRow[] => {
  const rows = new Map<number, ProductRow>();
  for (const l of lines) {
    const row = rows.get(l.productId) ?? { productId: l.productId, productName: l.productName, unit: l.unit, returnable: 0, lines: [] };
    row.returnable += l.returnable;
    row.lines.push(l);
    rows.set(l.productId, row);
  }
  return [...rows.values()];
};

const creditFor = (row: ProductRow, qty: number) => {
  let left = qty;
  let credit = 0;
  for (const l of row.lines) {
    const take = Math.min(left, l.returnable);
    credit += take * l.unitCost;
    left -= take;
  }
  return credit;
};

export function ReturnGoodsDialog({ order, onClose, onDone }: Props) {
  const toast = useToast();
  const rows = byProduct(order.lines);
  const [quantities, setQuantities] = useState<Record<number, string>>({});
  const [reason, setReason] = useState('');
  const [returnDate, setReturnDate] = useState(today());
  const [processing, setProcessing] = useState(false);

  const qty = (productId: number) => Number(quantities[productId] || 0);
  const total = rows.reduce((sum, r) => sum + creditFor(r, qty(r.productId)), 0);
  const valid = total > 0 && rows.every((r) => qty(r.productId) <= r.returnable + 1e-9) && reason.trim() !== '';

  const submit = async () => {
    setProcessing(true);
    const ok = await toast.run(
      () => purchaseApi.returnGoods(order.id, {
        date: returnDate,
        reason,
        items: rows.filter((r) => qty(r.productId) > 0).map((r) => ({ productId: r.productId, quantity: qty(r.productId) })),
      }),
      __('Return recorded. The goods left stock and the amount owed to the vendor was reduced.'),
    );
    setProcessing(false);
    if (ok) onDone();
  };

  return (
    <Dialog title={__('Return goods on :number').replace(':number', order.number)} size="lg" onClose={onClose} onSubmit={submit} submitLabel={__('Return goods')} submitDisabled={!valid || processing}>
      <div className="grid gap-3 sm:grid-cols-2">
        <div>
          <label className="label" htmlFor="ret-reason">{__('Reason')}</label>
          <input id="ret-reason" className="input" placeholder={__('e.g. damaged on delivery')} value={reason} onChange={(e) => setReason(e.target.value)} required autoFocus />
        </div>
        <div>
          <label className="label" htmlFor="ret-date">{__('Date')}</label>
          <input id="ret-date" type="date" className="input" value={returnDate} min={order.receivedDate ?? undefined} onChange={(e) => setReturnDate(e.target.value)} required />
        </div>
      </div>
      <table className="w-full">
        <thead className="border-b border-gray-300">
          <tr>
            <th className="th">{__('Product')}</th>
            <th className="th text-right">{__('Returnable')}</th>
            <th className="th w-32 text-right">{__('Return qty')}</th>
            <th className="th text-right">{__('Credit')}</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => {
            const over = qty(r.productId) > r.returnable + 1e-9;
            return (
              <tr key={r.productId} className="border-b border-gray-100">
                <td className="td">{r.productName}</td>
                <td className="td text-right tabular-nums">{quantity(r.returnable)} {r.unit.toLowerCase()}</td>
                <td className="td">
                  <input
                    aria-label={__('Return quantity for :product').replace(':product', r.productName)}
                    type="number" min="0" max={r.returnable} step="0.001"
                    className={`input text-right ${over ? 'border-red-400 text-red-600' : ''}`}
                    value={quantities[r.productId] ?? ''}
                    disabled={r.returnable === 0}
                    onChange={(e) => setQuantities({ ...quantities, [r.productId]: e.target.value })}
                  />
                </td>
                <td className="td text-right tabular-nums">{money(creditFor(r, Math.min(qty(r.productId), r.returnable)))}</td>
              </tr>
            );
          })}
        </tbody>
        <tfoot>
          <tr className="font-semibold">
            <td className="td" colSpan={3}>{__('Total credited by the vendor')}</td>
            <td className="td text-right tabular-nums">{money(total)}</td>
          </tr>
        </tfoot>
      </table>
      <p className="text-sm text-gray-500">{__('The vendor credits what you paid for the goods. They leave stock at their current average cost; any difference is booked to Inventory Loss / Adjustment.')}</p>
    </Dialog>
  );
}
