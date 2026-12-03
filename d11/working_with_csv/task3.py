import pandas as pd

# Read CSV file
df = pd.read_csv("marks.csv")

# Calculate average Maths marks
average = df["Maths"].mean()

print("Average Maths Marks:", average)

# Find index of highest Maths marks
topper_index = df["Maths"].idxmax()

# Get topper record
topper = df.loc[topper_index]

# Display topper details
print("\nMaths Topper:")
print("Student:", topper["Student"])
print("Maths Marks:", topper["Maths"])