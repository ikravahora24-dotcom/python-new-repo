class Fraction:
    def __init__(self, numerator, denominator):
        if denominator == 0:
            raise ValueError("Denominator cannot be zero.")

        self.numerator = numerator
        self.denominator = denominator

    def __add__(self, other):
        if not isinstance(other, Fraction):
            return NotImplemented

        new_num = (
            self.numerator * other.denominator
            + other.numerator * self.denominator
        )

        new_den = self.denominator * other.denominator

        return Fraction(new_num, new_den)

    def __str__(self):
        return f"{self.numerator}/{self.denominator}"


print("\n========== TASK 2: FRACTION ==========")

f1 = Fraction(1, 2)
f2 = Fraction(1, 3)

result = f1 + f2

print("First Fraction:", f1)
print("Second Fraction:", f2)
print("Addition Result:", result)