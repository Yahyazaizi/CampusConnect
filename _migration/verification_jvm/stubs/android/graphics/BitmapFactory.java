package android.graphics;
public class BitmapFactory {
    public static class Options { public boolean inJustDecodeBounds; public int outWidth, outHeight, inSampleSize; }
    public static Bitmap decodeStream(java.io.InputStream in, android.graphics.Rect r, Options o){return new Bitmap();}
    public static Bitmap decodeByteArray(byte[] b,int off,int len){return new Bitmap();}
}
