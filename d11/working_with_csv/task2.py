import pandas as pd

# Read CSV file
df = pd.read_csv("products.csv")

# Filter products where Price > 5000
filtered_data = df[df["Price"] > 5000]

# Display filtered products
print("Products with Price greater than 5000:")
print(filtered_data)