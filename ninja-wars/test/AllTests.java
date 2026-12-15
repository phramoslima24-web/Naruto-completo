/** Executa todos os testes do núcleo (sem Minecraft). O código de saída é != 0 se algum falhar. */
public class AllTests {
    public static void main(String[] args) throws Exception {
        CoreTest.main(args);
        ExtraTest.main(args);
        System.out.println("TODOS OS CONJUNTOS PASSARAM");
    }
}
