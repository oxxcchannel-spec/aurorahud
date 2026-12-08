import subprocess, time, sys
p = subprocess.Popen(["java","-Xmx2G","-jar","server.jar","nogui"], stdin=subprocess.PIPE, stdout=open("log.txt","w"), stderr=subprocess.STDOUT, text=True)
t0=time.time()
while time.time()-t0 < 240:
    if "Done (" in open("log.txt").read(): break
    time.sleep(1)
for line in open("../test_cmds.txt", encoding="utf-8"):
    line=line.rstrip("\n")
    if not line: continue
    if line.startswith("#WAIT"):
        time.sleep(int(line.split()[1])); continue
    p.stdin.write(line+"\n"); p.stdin.flush(); time.sleep(0.3)
try: p.wait(60)
except Exception: p.kill()
