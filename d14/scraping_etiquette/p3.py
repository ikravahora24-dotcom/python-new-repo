import requests

url = "https://httpbin.org/headers"

headers = {
    "User-Agent": "MyStudyBot/1.0"
}

response = requests.get(url, headers=headers)

data = response.json()

print("Response Headers Received by Server:")
print(data)

print("\nUser-Agent received by server:")
print(data["headers"]["User-Agent"])