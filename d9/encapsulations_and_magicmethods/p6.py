class Money:
    def __init__(self, amount, currency):
        self.amount = amount
        self.currency = currency

    def __lt__(self, other):
        if self.currency != other.currency:
            raise ValueError("Cannot compare different currencies.")

        return self.amount < other.amount

    def __gt__(self, other):
        if self.currency != other.currency:
            raise ValueError("Cannot compare different currencies.")

        return self.amount > other.amount

    def __str__(self):
        return str(self.amount) + " " + self.currency


print("\n========== TASK 6: MONEY ==========")

m1 = Money(500, "INR")
m2 = Money(1000, "INR")

print("First Amount:", m1)
print("Second Amount:", m2)

print("Is first amount smaller?", m1 < m2)
print("Is first amount greater?", m1 > m2)

# Test different currencies
m3 = Money(500, "USD")

try:
    print(m1 < m3)
except ValueError as error:
    print("Error:", error)