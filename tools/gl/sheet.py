import sys
from PIL import Image
out,cols,w=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]); fs=sys.argv[4:]
h=w*720//1600; rows=(len(fs)+cols-1)//cols
o=Image.new('RGB',(cols*w,rows*h))
for i,f in enumerate(fs): o.paste(Image.open(f).resize((w,h),Image.LANCZOS),((i%cols)*w,(i//cols)*h))
o.save(out)
