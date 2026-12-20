#this one without  
#file = open("my_story.txt",'r')
#for line in file:
#    line = line.strip()
#print(line,"length:",len(line))
#file.close()
#this one is with (with)
with open("my_story.txt","r")as file:
    for line in file:
        line = line.strip()
        print(line,"length:",len(line))