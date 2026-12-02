class Wallet:
    def __init__(self, balance=0):
        self.__balance = balance

    @property
    def balance(self):
        return self.__balance

    def deposit(self, amount):
        if amount > 0:
            self.__balance += amount
            print("Amount deposited successfully!")
        else:
            print("Deposit amount must be positive.")

    def withdraw(self, amount):
        if amount > 0:
            if amount <= self.__balance:
                self.__balance -= amount
                print("Amount withdrawn successfully!")
            else:
                print("Insufficient balance.")
        else:
            print("Withdrawal amount must be positive.")


print("========== TASK 1: WALLET ==========")

w = Wallet(5000)

print("Current Balance:", w.balance)

w.deposit(2000)
print("Balance after deposit:", w.balance)

w.withdraw(1000)
print("Balance after withdrawal:", w.balance)

w.withdraw(10000)
