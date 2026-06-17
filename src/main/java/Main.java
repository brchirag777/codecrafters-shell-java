
import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner sc= new Scanner(System.in);
        
        while(true){
        System.out.print("$ ");
        String input = sc.nextLine();

        if(input.startsWith("echo")){
            System.out.println("$ "+input.substring(4));
        }

        if(input.equals("exit"))break;
        // System.out.println(input+": command not found");
        }
    }
}
