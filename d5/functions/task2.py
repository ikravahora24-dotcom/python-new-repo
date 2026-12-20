
class Counter:

    # Class attribute
    count = 0

    def __init__(self):
        Counter.count += 1

    @classmethod
    def get_count(cls):
        return cls.count


# Creating five objects
obj1 = Counter()
obj2 = Counter()
obj3 = Counter()
obj4 = Counter()
obj5 = Counter()

# Displaying total objects
print("Total Counter objects:", Counter.get_count())
