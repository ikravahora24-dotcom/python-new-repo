import requests

url = input("Enter Website URL: ")

try:
    response = requests.get(url)

    print("Status Code:", response.status_code)

    if response.status_code == 200:
        print("Website is Online")
    else:
        print("Website is Offline")

except:
    print("Invalid URL or Connection Failed")