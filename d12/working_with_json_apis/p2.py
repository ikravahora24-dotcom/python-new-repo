import requests

url = "https://jsonplaceholder.typicode.com/users/5"

response = requests.get(url)

user = response.json()

print("User Name:", user["name"])
print("Company Name:", user["company"]["name"])