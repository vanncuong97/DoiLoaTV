package vn.cuong.doiloa;

public class FeedbackTest {
    private static int n;
    static void check(boolean v) { if(!v) throw new AssertionError("check "+n);n++; }
    public static void main(String[] args) {
        int[] code={0,1,10,11};
        String[] messages={"Đang sử dụng loa TV","Đang sử dụng loa ngoài","Đã chuyển qua loa TV","Đã chuyển ra loa ngoài"};
        int[] clip={R.raw.using_tv,R.raw.using_optical,R.raw.changed_tv,R.raw.changed_optical};
        for(int i=0;i<code.length;i++) {
            int c=code[i];
            check(Feedback.text(c).equals(messages[i]));
            check(Feedback.device(c)==(i%2));
            check(Feedback.clip(c)==clip[i] && clip[i]!=0);
        }
        for(int c:new int[]{2,3,20,21,22,23,24,25,30,31,32,33,34,-1,103}) {
            check(Feedback.device(c)==Feedback.ERROR);
            check(Feedback.clip(c)==0);
            check(!Feedback.text(c).contains("Đang sử dụng"));
        }
        System.out.println("Feedback: "+n+" checks passed");
    }
}
