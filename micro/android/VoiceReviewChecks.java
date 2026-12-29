package lab.pocket;

public final class VoiceReviewChecks {
    private static void expect(String expected,String actual) {
        if(!java.util.Objects.equals(expected,actual))throw new AssertionError(expected+" vs "+actual);
    }
    public static void main(String[] args) {
        VoiceReview review=new VoiceReview();
        for(String text:new String[]{"No"," No thanks! ","Cancel.","Cancel that","please cancel","Never mind","Do not confirm","Don't run","stop","do not do it"})
            expect("cancel",review.decide(text));
        for(String text:new String[]{"can some","so","counsel","stock","dear","know","yes?","confirm?","run again","no, confirm","don't cancel","yes but wait","reconfirm","confirm cancel","run workflow test","",null})
            expect(null,review.decide(text));
        expect("confirm",review.decide("Confirm."));
        expect("yes",review.decide(" YES! "));
        expect("run",review.decide("Run"));
        for(String text:new String[]{"don't","do not","no","never","please cancel","stop","wait","hey pocket no"}) {
            VoiceReview turn=new VoiceReview();
            turn.partial(text);
            turn.partial("confirm");
            for(String approval:new String[]{"confirm","run","yes"})expect(null,turn.decide(approval));
            expect("cancel",turn.decide("cancel"));
        }
        Shell shell=new Shell();
        for(String decline:new String[]{"No.", "Cancel that.", "Do not confirm."}) {
            shell.submitLocal("ten plus twenty");
            if(!shell.reviewing())throw new AssertionError("missing proposal");
            VoiceReview ambiguous=new VoiceReview();
            ambiguous.partial("do not");
            expect(null,ambiguous.decide("Confirm."));
            expect(null,ambiguous.decide("can some"));
            if(!shell.reviewing())throw new AssertionError("lost proposal");
            expect("Cancelled.",shell.submitLocal(new VoiceReview().decide(decline)));
            if(shell.reviewing() || !shell.result().isEmpty())throw new AssertionError("unexpected action");
        }
        shell.submitLocal("ten plus twenty");
        expect("Total\n30",shell.submitLocal(new VoiceReview().decide("Confirm.")));
        System.out.println("PASS review replies, negation veto and turn isolation");
    }
}
