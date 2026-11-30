package android.graphics;
public class ImageDecoder {
    public static final int ALLOCATOR_SOFTWARE = 1;
    public static class Source {}
    public static class ImageInfo { public Size getSize(){return new Size();} }
    public static class Size { public int getWidth(){return 1;} public int getHeight(){return 1;} }
    public interface OnHeaderDecodedListener { void onHeaderDecoded(ImageDecoder d, ImageInfo i, Source s); }
    public void setAllocator(int a){} public void setTargetSize(int w,int h){}
    public static Source createSource(android.content.ContentResolver r, android.net.Uri u){return new Source();}
    public static Bitmap decodeBitmap(Source s, OnHeaderDecodedListener l){return new Bitmap();}
}
