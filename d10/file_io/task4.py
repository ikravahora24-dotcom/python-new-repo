with open("input.txt","r")as file:
    content=file.read()
    with open("copy.txt","w") as file:
        file.write(content)
        print("file copied successfully!")
 #file = open("input.txt","r")
 # content=file.read()
 #file.close()
 #file=open("copy.txt","w")
 #file.write(content)      
 #print("file copied successfully!")
 