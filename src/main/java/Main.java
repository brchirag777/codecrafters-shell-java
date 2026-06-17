
import java.util.*;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner sc= new Scanner(System.in);
        
        while(true){
        System.out.print("$ ");
        String input = sc.nextLine();

        if(input.startsWith("type")){
            if(input.substring(5).startsWith("echo") || input.substring(5).startsWith("exit") || input.substring(5).startsWith("type")){
                System.out.println(input.substring(5)+" is a shell builtin");
            }
            else if(input.length()<5){
                System.out.println("invalid_command: not found");
            }
            else{
                System.out.println(input.substring(5)+": not found");
            }
        }

        else if(input.startsWith("echo")){
            System.out.println(input.substring(5));
            continue;
        }

        else if(input.equals("exit"))break;
        else System.out.println(input+": command not found");
        }
    }
}
