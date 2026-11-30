import { today } from '../../lib/format';
import type { Invoice } from './types';

/** Due today is not overdue yet, the same rule as the receivables aging report. */
export const isOverdue = (invoice: Invoice): boolean => invoice.outstanding > 0 && invoice.dueDate < today();
