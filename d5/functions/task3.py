
import math

class Circle:

    def __init__(self, radius):
        self.radius = radius

    @property
    def area(self):
        return math.pi * self.radius * self.radius

    @property
    def circumference(self):
        return 2 * math.pi * self.radius


# Create an object
c1 = Circle(5)

# Display the results
print("Radius:", c1.radius)
print("Area:", c1.area)
print("Circumference:", c1.circumference)
