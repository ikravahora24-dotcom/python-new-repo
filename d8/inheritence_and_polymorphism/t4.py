class Bird:
    def fly(self):
        print("Bird flies using its wings.")


class Airplane:
    def fly(self):
        print("Airplane flies using its engines.")


class Drone:
    def fly(self):
        print("Drone flies using its propellers.")


def make_fly(obj):
    obj.fly()


print("\n==========  DUCK TYPING ==========")

b = Bird()
a = Airplane()
d = Drone()

make_fly(b)
make_fly(a)
make_fly(d)
