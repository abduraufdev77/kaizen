package org.example.erp.modules.purchasing.application.enums;

/** Against what has been billed; an order that is not yet received is always UNPAID. */
public enum PaymentProgress { UNPAID, PARTIAL, PAID, RETURNED }
