
import requests
from bs4 import BeautifulSoup

# 1. Website URL
url = "https://example.com"

# 2. Send live GET request
response = requests.get(url, timeout=15)

# 3. Check successful response
response.raise_for_status()

# 4. Parse HTML
soup = BeautifulSoup(response.text, "html.parser")

# 5. Extract page title
title = soup.title.get_text(strip=True) if soup.title else "Title not found"

# 6. Extract the first link
link = soup.find("a")

if link:
    destination_url = link.get("href")
else:
    destination_url = "No link found on this page"

# 7. Print results
print("Main Title:", title)
print("Destination URL:", destination_url)
