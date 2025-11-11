package service.impl;

import domain.Account;
import domain.Customer;
import domain.Transaction;
import domain.Type;
import exception.AccountNotFoundException;
import exception.InsufficientFundsException;
import exception.ValidationException;
import repository.AccountRepository;
import repository.CustomerRepository;
import repository.TransactionRepository;
import service.BankService;
import util.Validation;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class BankServiceImpl implements BankService {

    private final AccountRepository accountRepository=new AccountRepository();
    private final TransactionRepository transactionRepository=new TransactionRepository();
    private final CustomerRepository customerRepository=new CustomerRepository();

    private final Validation<String> validationName=name->{
      if(name==null || name.isBlank()) throw new ValidationException("Name cannot be null");
    };

    private final Validation<String> validationEmail=email->{
        if(email==null || !email.contains("@")) throw new ValidationException("Email is required and it should be in proper format");
    };

    private final Validation<String> validationType=type->{
        if(type==null || !(type.equalsIgnoreCase("SAVINGS") || type.equalsIgnoreCase("CURRENT")))
            throw new ValidationException("Type Should be SAVINGS/CURRENT");
    };

    private final Validation<Double> validationAmountPositive=amount->{
        if(amount==null || amount<0)
            throw new ValidationException("Please enter a valid amount");
    };

    @Override
    public String openAccount(String name, String email, String accountType) {
        validationName.validate(name);
        validationEmail.validate(email);
        validationType.validate(accountType);
        String customerId= UUID.randomUUID().toString();
        Customer c=new Customer(customerId,name,email);
        customerRepository.save(c);
       // String accountNumber= UUID.randomUUID().toString();
        String accountNumber = getAccountNumber();
        Account account=new Account(accountNumber,customerId,accountType,0);
        accountRepository.save(account);
        return accountNumber;
    }

    @Override
    public List<Account> listAccounts() {
        return accountRepository.findAll().stream().sorted(Comparator.comparing(Account::getAccountNumber))
                .collect(Collectors.toList());
    }

    @Override
    public void deposit(String accountNumber, Double amount, String note) {
        validationAmountPositive.validate(amount);
        Account account=accountRepository.findByNumber(accountNumber).orElseThrow(()->new AccountNotFoundException("Account not found "+ accountNumber));
        account.setBalance(account.getBalance()+amount);
        Transaction transaction=new Transaction(UUID.randomUUID().toString(),accountNumber, Type.DEPOSIT,amount, LocalDateTime.now(),note);
        transactionRepository.add(transaction);
    }

    @Override
    public void withdraw(String accountNumber, Double amount, String note) {
        validationAmountPositive.validate(amount);
        Account account=accountRepository.findByNumber(accountNumber).orElseThrow(()->new AccountNotFoundException("Account not found "+ accountNumber));
        if(account.getBalance()<amount) throw new InsufficientFundsException("Insufficient balance");
        account.setBalance(account.getBalance()-amount);
        Transaction transaction=new Transaction(UUID.randomUUID().toString(),accountNumber, Type.WITHDRAW,amount, LocalDateTime.now(),note);
        transactionRepository.add(transaction);
    }

    @Override
    public void transfer(String from, String to, Double amount, String note) {
        if(from.equals(to)) throw new ValidationException("Cannot Transfer to your own account");
        Account fromAccount=accountRepository.findByNumber(from).orElseThrow(()->new AccountNotFoundException("Account not found: "+ from));
        Account toAccount=accountRepository.findByNumber(to).orElseThrow(()->new AccountNotFoundException("Account not found: "+ to));
        if(fromAccount.getBalance()<amount) throw new InsufficientFundsException("Insufficient fund");
        fromAccount.setBalance(fromAccount.getBalance()-amount);
        Transaction fromTransaction=new Transaction(UUID.randomUUID().toString(),from, Type.TRANSFER_OUT,amount, LocalDateTime.now(),note);
        transactionRepository.add(fromTransaction);
        toAccount.setBalance(toAccount.getBalance()+amount);
        Transaction toTransaction=new Transaction(UUID.randomUUID().toString(),to, Type.TRANSFER_IN,amount, LocalDateTime.now(),note);
        transactionRepository.add(toTransaction);
    }

    @Override
    public List<Transaction> getStatement(String accountNumber) {
        return transactionRepository.finByAccount(accountNumber).stream()
                .sorted(Comparator.comparing(Transaction::getTimestamp)).collect(Collectors.toList());
    }

    @Override
    public List<Account> searchAccountsByCustomerName(String q) {
        String query = (q==null) ? "": q.toLowerCase();
//        List<Account> accounts=new ArrayList<>();
//        for (Customer c:customerRepository.findAll()){
//          if(c.getName().toLowerCase().contains(query)){
//              accounts.addAll(accountRepository.findByCustomerId(c.getId()));
//          }
//        }
//        accounts.sort(Comparator.comparing(Account::getAccountNumber));

        return customerRepository.findAll().stream()
                .filter(c->c.getName().toLowerCase().contains(query))
                .flatMap(c->accountRepository.findByCustomerId(c.getId()).stream())
                .sorted(Comparator.comparing(Account::getAccountNumber))
                .collect(Collectors.toList());
        //return accounts;
    }

    private String getAccountNumber() {
        int size=accountRepository.findAll().size()+1;
        return String.format("AC%06d",size);
    }
}
