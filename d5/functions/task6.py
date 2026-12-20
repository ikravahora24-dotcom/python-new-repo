class Rectangle:
    def __init__(self, l, b):
        self.length = l
        self.breadth = b

    def calculate_area(self):
        return self.length * self.breadth

    def __eq__(self, obj):
        if isinstance(obj, Rectangle):
            return self.calculate_area() == obj.calculate_area()
        return NotImplemented


first = Rectangle(5, 10)
second = Rectangle(2, 25)

print("First Rectangle Area:", first.calculate_area())
print("Second Rectangle Area:", second.calculate_area())

if first == second:
    print("Both rectangles have equal areas.")
else:
    print("Both rectangles have different areas.")