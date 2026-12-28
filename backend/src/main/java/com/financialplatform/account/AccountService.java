package com.financialplatform.account;

import java.util.Currency;
import java.util.List;
import java.util.UUID;

import com.financialplatform.audit.AuditService;
import com.financialplatform.customer.Customer;
import com.financialplatform.customer.CustomerService;
import com.financialplatform.shared.BusinessRuleException;
import com.financialplatform.shared.ConflictException;
import com.financialplatform.shared.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AccountService {

    private final AccountRepository accounts;
    private final CustomerService customers;
    private final AuditService audit;

    AccountService(AccountRepository accounts, CustomerService customers, AuditService audit) {
        this.accounts = accounts;
        this.customers = customers;
        this.audit = audit;
    }

    @Transactional
    public Account open(UUID customerId, String number, String currency) {
        if (customers.get(customerId).getStatus() != Customer.Status.ACTIVE) {
            throw new BusinessRuleException("El cliente no está activo");
        }
        requireIsoCurrency(currency);
        if (accounts.existsByNumber(number)) {
            throw new ConflictException("Ya existe una cuenta con ese número");
        }
        Account account = accounts.save(new Account(customerId, number, currency));
        audit.record("ACCOUNT_OPENED", "account", account.getId());
        return account;
    }

    public Account get(UUID id) {
        return accounts.findById(id).orElseThrow(AccountService::notFound);
    }

    public List<Account> listByCustomer(UUID customerId) {
        customers.get(customerId);
        return accounts.findByCustomerIdOrderByCreatedAtAscIdAsc(customerId);
    }

    /** Bloquea la cuenta hasta el fin de la transacción en curso, para modificar el saldo sin carreras. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Account lock(UUID id) {
        return accounts.findForUpdate(id).orElseThrow(AccountService::notFound);
    }

    private static void requireIsoCurrency(String currency) {
        try {
            Currency.getInstance(currency);
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException("Moneda desconocida");
        }
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Cuenta no encontrada");
    }
}
