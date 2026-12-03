import pandas as pd

data = pd.read_csv("products.csv")

print("first two rows:")
print(data.head(4))
print("\n total dimensions:")
print(data.shape)