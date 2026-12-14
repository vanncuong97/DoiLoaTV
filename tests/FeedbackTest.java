package vn.cuong.doiloa;

public class FeedbackTest {
    private static int n;
    static void check(boolean v) { if(!v) throw new AssertionError("check "+n);n++; }
    public static void main(String[] args) {
        int[] code={0,1,10,11};
        String[] messages={"Đang sử dụng loa TV","Đang sử dụng loa ngoài","Đã chuyển qua loa TV","Đã chuyển ra loa ngoài"};
        for(int i=0;i<code.length;i++) {
            int c=code[i];
            check(Feedback.text(c).equals(messages[i]));
            check(Feedback.device(c)==(i%2));
            check(Feedback.spoken(c).equals(messages[i].replace("TV","ti vi")+"."));
        }
        for(int c:new int[]{20,21,22,23,24,-1,103}) {
            check(Feedback.device(c)==Feedback.ERROR);
            check(!Feedback.spoken(c).contains("Đã chuyển"));
            check(!Feedback.text(c).contains("Đang sử dụng"));
        }
        System.out.println("Feedback: "+n+" checks passed");
    }
}
