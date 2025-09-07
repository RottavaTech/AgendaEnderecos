package br.unipar.devbackend.agendaenderecos;

import br.unipar.devbackend.agendaenderecos.dao.ClienteDAO;
import br.unipar.devbackend.agendaenderecos.dao.EnderecoDAO;
import br.unipar.devbackend.agendaenderecos.model.Cliente;
import br.unipar.devbackend.agendaenderecos.model.Endereco;
import br.unipar.devbackend.agendaenderecos.model.utils.EntityManagerUtil;
import br.unipar.devbackend.agendaenderecos.service.ViaCepService;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        // inicia EMF e EM
        EntityManagerUtil.getEmf();
        var em = EntityManagerUtil.getEm();

        EnderecoDAO enderecoDAO = new EnderecoDAO(em);
        ClienteDAO clienteDAO = new ClienteDAO(em);

        Scanner sc = new Scanner(System.in);
        System.out.print("Coloque o CEP: ");
        String cep = sc.nextLine().trim();

        // busca no banco
        Endereco endereco = enderecoDAO.findOneByCep(cep);

        if (endereco != null) {
            System.out.println("CEP encontrado no banco: " + endereco);

            // Verifica se precisa enriquecer (se algum campo essencial estiver vazio)
            boolean needsEnrich = isBlank(endereco.getLogradouro())
                    || isBlank(endereco.getBairro())
                    || isBlank(endereco.getLocalidade())
                    || isBlank(endereco.getUf());

            if (needsEnrich) {
                System.out.println("Endereço cadastrado tem campos faltando, tentando enriquecer via ViaCEP...");
                try {
                    Endereco via = ViaCepService.buscarEnderecoPorCep(cep);
                    boolean changed = false;

                    if (isBlank(endereco.getLogradouro()) && !isBlank(via.getLogradouro())) {
                        endereco.setLogradouro(via.getLogradouro()); changed = true;
                    }
                    if (isBlank(endereco.getBairro()) && !isBlank(via.getBairro())) {
                        endereco.setBairro(via.getBairro()); changed = true;
                    }
                    if (isBlank(endereco.getLocalidade()) && !isBlank(via.getLocalidade())) {
                        endereco.setLocalidade(via.getLocalidade()); changed = true;
                    }
                    if (isBlank(endereco.getUf()) && !isBlank(via.getUf())) {
                        endereco.setUf(via.getUf()); changed = true;
                    }
                    if (endereco.getDataCadastro() == null && via.getDataCadastro() != null) {
                        endereco.setDataCadastro(via.getDataCadastro()); changed = true;
                    }

                    if (changed) {
                        Endereco updated = enderecoDAO.editar(endereco);
                        if (updated != null) {
                            endereco = updated;
                            System.out.println("Endereço enriquecido com sucesso: " + endereco);
                        } else {
                            System.out.println("Falha ao salvar enriquecimento do endereço...");
                        }
                    } else {
                        System.out.println("ViaCEP não trouxe novos dados...");
                    }
                } catch (Exception ex) {
                    System.out.println("Não foi possível consultar ViaCEP..." + ex.getMessage());
                }
            }

        } else {
            // CEP não está no banco ele consulta ViaCEP, persiste endereço completo
            System.out.println("CEP não encontrado... consultando ViaCEP...");
            try {
                Endereco via = ViaCepService.buscarEnderecoPorCep(cep);
                Endereco saved = enderecoDAO.gravar(via);
                if (saved == null) {
                    System.out.println("Erro ao gravar o endereço no banco...");
                    EntityManagerUtil.closeEmf();
                    return;
                }
                endereco = saved;
                System.out.println("Novo endereço cadastrado: " + endereco);
            } catch (Exception e) {
                System.out.println("Erro ao consultar ViaCEP: " + e.getMessage());
                EntityManagerUtil.closeEmf();
                return;
            }
        }

        // Cadastro do cliente
        System.out.print("Coloque o nome do cliente: ");
        String nome = sc.nextLine().trim();

        System.out.print("Coloque o email do cliente (ou enter para pular): ");
        String email = sc.nextLine().trim();

        System.out.print("Coloque sua data de nascimento (ou enter para pular: ");
        String dn = sc.nextLine().trim();

        LocalDate dataNascimento = null;
        if (!dn.isEmpty()) {
            try {
                dataNascimento = LocalDate.parse(dn); // tenta ISO
            } catch (DateTimeParseException ex1) {
                try {
                    DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy");
                    dataNascimento = LocalDate.parse(dn, f); // tenta dd/MM/yyyy
                } catch (DateTimeParseException ex2) {
                    System.out.println("Formato de data está inválido...");
                }
            }
        }

        Cliente cliente = new Cliente();
        cliente.setNome(nome);
        cliente.setEmail(email.isEmpty() ? null : email);
        cliente.setDataNascimento(dataNascimento);

        Cliente clienteSalvo = clienteDAO.gravar(cliente);
        if (clienteSalvo == null) {
            System.out.println("Erro ao gravar cliente...");
            EntityManagerUtil.closeEmf();
            return;
        }

        // vincula endereco ao cliente
        try {
            endereco.setCliente(clienteSalvo);
            Endereco updated = enderecoDAO.editar(endereco);
            if (updated != null) {
                System.out.println("Cliente cadastrado e vinculado ao endereço com exito");
                System.out.println("Cliente: " + clienteSalvo);
                System.out.println("Endereco vinculado: " + updated);
            } else {
                System.out.println("Erro ao vincular endereço ao cliente.");
            }
        } catch (Exception ex) {
            System.out.println("Erro ao vincular endereço ao cliente: " + ex.getMessage());
        } finally {
            EntityManagerUtil.closeEmf();
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}

//public class Main {
//
// public static void main(String[] args) {
// EntityManagerUtil.getEmf();
//
// Endereco endereco = new Endereco();
// endereco.setCep("85420-000");
// endereco.setLogradouro("Rua Fernando");
// endereco.setBairro("Bairro Fernando");
// endereco.setComplemento("Complemento Fernando");
// endereco.setLocalidade("Localidade Fernando");
// endereco.setUf("SP");
//
// EnderecoDAO dao = new EnderecoDAO(EntityManagerUtil.getEm());
// dao.gravar(endereco);
//
// EntityManagerUtil.closeEmf();
// }
//
//
//}
// public static void main(String[] args) {
//
// Inicializa a EntityManagerFactory
// EntityManagerUtil.getEmf();
//
//
// Cria o EntityManager
// EntityManager em = EntityManagerUtil.getEm();
// Cliente cliente = em.find(Cliente.class, 1);
//
// try {
// em.getTransaction().begin();
// em.remove(cliente);
// em.getTransaction().commit();
//
// System.out.println("Email novo do " + cliente.getNome() + ": " + cliente.getEmail());
//
// } catch (Exception ex) {
// em.getTransaction().rollback();
// System.out.println("algo de errado não deu certo: " + ex.getMessage());
// } finally {
// if (em.isOpen()) {
// em.close();
// System.out.println("EntityManager fechado");
// }
// System.out.println("cliente removido: " + cliente.getNome());
// }
//
//
// Fecha a EntityManagerFactory
// EntityManagerUtil.closeEmf();
// }
//}
//public class Main {
//
// public static void main(String[] args) {
//
// Inicializa a EntityManagerFactory
// EntityManagerUtil.getEmf();
//
//
// Cria o EntityManager
// EntityManager em = EntityManagerUtil.getEm();
//
// try {
//
// Busca o cliente com ID 1
// Cliente cliente = em.find(Cliente.class, 1);
//
// System.out.println("Email do " + cliente.getNome() + ": " + cliente.getEmail());
//
//
// Altera o email
// cliente.setEmail("");
//
//
// Persistência da alteração
// em.getTransaction().begin();
// em.merge(cliente);
// em.getTransaction().commit();
//
// System.out.println("Email novo do " + cliente.getNome() + ": " + cliente.getEmail());
//
// } catch (Exception ex) {
// em.getTransaction().rollback();
// System.out.println("Erro ao persistir o cliente: " + ex.getMessage());
// } finally {
// if (em.isOpen()) {
// em.close();
// System.out.println("EntityManager fechado");
// }
// }
//
//
// Fecha a EntityManagerFactory
// EntityManagerUtil.closeEmf();
// }
//}
//public class Main {
//
// public static void main(String[] args) {
// EntityManagerUtil.getEmf();
// EntityManager em = EntityManagerUtil.getEm();
// List<Cliente> clientes = new ArrayList<>();
// clientes = em.createQuery("SELECT T FROM Cliente T", Cliente.class).getResultList();
//
// for (Cliente cli : clientes) {
// System.out.println(cli.getId() + " - " + cli.getNome());
// }
//
// EntityManagerUtil.closeEmf();
// EntityManagerUtil.getEmf();
// EntityManager em = EntityManagerUtil.getEm();
// Cliente cliente = em.find(Cliente.class, 1);
//
// System.out.println("Cliente: " + cliente.getNome() +
// ", Email: " + cliente.getEmail() +
// ", Data de Nascimento: " + cliente.getDataNascimento());
// System.out.println("Endereços do Cliente " + cliente.getNome());
// for (Endereco end : cliente.getEnderecos()) {
// System.out.println("CEP: " + end.getCep() +
// ", Logradouro: " + end.getLogradouro() +
// ", Bairro: " + end.getBairro() +
// ", Localidade: " + end.getLocalidade() + "/" + end.getUf());
//
// }
// EntityManagerUtil.getEmf();
//
// Cliente cliente = new Cliente();
// cliente.setNome("joao");
// cliente.setEmail("joao");
// cliente.setDataNascimento(LocalDate.parse("1999-01-01"));
//
// Endereco endereco = new Endereco();
// endereco.setCep("123");
// endereco.setLogradouro("Rua Fernando");
// endereco.setBairro("Bairro");
// endereco.setLocalidade("Complemento");
// endereco.setUf("SP");
// endereco.setCep("123");
// endereco.setCliente(cliente);
//
// cliente.getEnderecos().add(endereco);
//
// EntityManager em = EntityManagerUtil.getEm();
// try {
// em.getTransaction().begin();
// em.persist(cliente);
// em.getTransaction().commit();
// }catch(Exception ex){
// em.getTransaction().rollback();
// System.out.println("Erro ao persistir o cliente: " + ex.getMessage());
// }finally {
// if(em.isOpen()){
// em.close();
// System.out.println("EntityManager fechado");
// }
// EntityManagerUtil.closeEmf();
// }
// primeiro contato com entmanager, persistimos o endereço
// System.out.println("Hello World");
//
// Endereco endereco = new Endereco();
// endereco.setCep("123-456-789");
// endereco.setLogradouro("Rua Fernando");
// endereco.setComplemento("Complemento");
// endereco.setBairro("Bairro");
// endereco.setLocalidade("toledo");
// endereco.setUf("SP");
//
// EntityManager em = EntityManagerUtil.getEm();
// try {
// em.getTransaction().begin();
// em.persist(endereco);
// em.getTransaction().commit();
//
// } catch (Exception ex) {
// em.getTransaction().rollback();
// System.out.println("Erro ao persistir o endereço: " + ex.getMessage());
// } finally {
// if (em.isOpen()){
// em.close();
// System.out.println("EntityManager fechado.");
//
// }
// EntityManagerUtil.closeEmf();
// }
//
// }
//}
