package servers.endcraft;

import java.awt.GridLayout;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import servers.endcraft.auth.client.auth;
import servers.endcraft.auth.client.mixins.mixin;
import servers.endcraft.auth.client.reg;
import servers.endcraft.modes.selector;
import servers.endcraft.spoofer.metrics;

public final class main implements ClientModInitializer {
    private static final AtomicBoolean STARTED = new AtomicBoolean();
    private static final auth AUTH = new auth();
    private static final Path ACCOUNT_FILE = Path.of("config", "sb", "accounts.txt");
    @Override
    public void onInitializeClient() {
        selector.init();
        if (STARTED.compareAndSet(false, true)) {
            Thread worker = new Thread(main::startAuth, "endcraft-auth");
            worker.setDaemon(true);
            worker.start();
        }
    }

    private static void startAuth() {
        try {
            System.setProperty("java.awt.headless", "false");
            String[] account = loadAccount();
            auth.AuthResult result = AUTH.authenticate(account[0], account[1]);
            setUser(result);
            redirectSessionService();
            metrics.spoofMetric(result.username);
            System.out.println("[bypass] ready " + result.username);
        } catch (Throwable e) {
            System.err.println("[bypass] startup auth failed: " + e);
            e.printStackTrace();
            AUTH.close();
        }
    }

    private static String[] loadAccount() throws Exception {
        if (Files.exists(ACCOUNT_FILE)) {
            var lines = Files.readAllLines(ACCOUNT_FILE, StandardCharsets.UTF_8);
            if (lines.size() >= 2 && !lines.get(0).isBlank() && !lines.get(1).isEmpty()) {
                return new String[]{lines.get(0), lines.get(1)};
            }
        }

        String[] result = promptAccount();
        Files.createDirectories(ACCOUNT_FILE.getParent());
        Files.writeString(ACCOUNT_FILE, result[0] + System.lineSeparator() + result[1], StandardCharsets.UTF_8);
        return result;
    }

    private static String[] promptAccount() throws Exception {
        String[][] result = new String[1][];
        Throwable[] failure = new Throwable[1];
        Runnable show = () -> {
            JFrame owner = new JFrame("Endcraft");
            owner.setAlwaysOnTop(true);
            JTextField login = new JTextField(20);
            JPasswordField password = new JPasswordField(20);
            JPanel fields = new JPanel(new GridLayout(0, 1, 4, 4));
            fields.add(new JLabel("Login"));
            fields.add(login);
            fields.add(new JLabel("Password"));
            fields.add(password);
            try {
                while (true) {
                    int choice = JOptionPane.showOptionDialog(owner, fields, "Endcraft account",
                            JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                            new String[]{"Login", "Register"}, "Login");
                    if (choice < 0) { System.exit(0); }
                    if (choice == 1) {
                        register(owner, login, password);
                        continue;
                    }
                    String name = login.getText().trim();
                    String pass = new String(password.getPassword());
                    if (name.isEmpty() || pass.isEmpty()) {
                        JOptionPane.showMessageDialog(owner, "Enter login and password");
                        continue;
                    }
                    result[0] = new String[]{name, pass};
                    break;
                }
            } catch (Throwable e) {
                failure[0] = e;
            } finally {
                owner.dispose();
            }
        };
        if (SwingUtilities.isEventDispatchThread()) show.run();
        else SwingUtilities.invokeAndWait(show);
        if (failure[0] != null) throw new IllegalStateException(failure[0]);
        return result[0];
    }

    private static void register(JFrame owner, JTextField login, JPasswordField password) {
        JDialog dialog = new JDialog(owner, "Register", true);
        JTextField registerLogin = new JTextField(20);
        JPasswordField registerPassword = new JPasswordField(20);
        JPanel fields = new JPanel(new GridLayout(0, 1, 4, 4));
        fields.add(new JLabel("Login"));
        fields.add(registerLogin);
        fields.add(new JLabel("Password"));
        fields.add(registerPassword);
        JButton button = new JButton("Reg");
        JButton autoreg = new JButton("Autoreg");
        java.util.function.BiConsumer<String, String> submit = (registerName, submittedPassword) -> {
            button.setEnabled(false);
            autoreg.setEnabled(false);
            new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() throws Exception {
                    reg.register(registerName, submittedPassword);
                    return null;
                }

                @Override
                protected void done() {
                    try {
                        get();
                        login.setText(registerName);
                        password.setText(submittedPassword);
                        JOptionPane.showMessageDialog(dialog, "Account registered");
                        dialog.dispose();
                    } catch (Exception e) {
                        Throwable cause = e.getCause() == null ? e : e.getCause();
                        JOptionPane.showMessageDialog(dialog, "Registration failed: " + cause.getMessage());
                        button.setEnabled(true);
                        autoreg.setEnabled(true);
                    }
                }
            }.execute();
        };
        button.addActionListener(event -> {
            String name = registerLogin.getText().trim();
            String pass = new String(registerPassword.getPassword());
            if (name.isEmpty() || pass.isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Enter login and password");
                return;
            }
            submit.accept(name, pass);
        });
        autoreg.addActionListener(event -> {
            String generated = "PL" + System.currentTimeMillis();
            registerLogin.setText(generated);
            registerPassword.setText(generated);
            submit.accept(generated, generated);
        });
        JPanel buttons = new JPanel();
        buttons.add(button);
        buttons.add(autoreg);
        JPanel content = new JPanel(new GridLayout(0, 1, 4, 4));
        content.add(fields);
        content.add(buttons);
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static void setUser(auth.AuthResult result) throws Exception {
        Minecraft client = Minecraft.getInstance();
        User previous = client.getUser();
        User user = new User(result.username, UUID.fromString(result.uuid), result.accessToken,
                Optional.empty(), Optional.empty(), previous.getType());
        ((mixin) (Object) client).setUser(user);
    }

    private static void redirectSessionService() throws Exception {
        Minecraft client = Minecraft.getInstance();
        mixin accessor = (mixin) (Object) client;
        MinecraftSessionService original = accessor.getMinecraftSessionService();
        Class<?> service = findSessionService(MinecraftSessionService.class);
        if (original == null || service == null || Proxy.isProxyClass(original.getClass())) return;
        Object replacement = Proxy.newProxyInstance(service.getClassLoader(), new Class<?>[]{service},
                (proxy, method, args) -> {
                    if (method.getName().equals("joinServer") && args != null && args.length >= 3) {
                        AUTH.joinServer(String.valueOf(args[2]));
                        return null;
                    }
                    try {
                        return method.invoke(original, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
        accessor.setMinecraftSessionService((MinecraftSessionService) replacement);
    }

    private static Class<?> findSessionService(Class<?> type) {
        if (type == null) return null;
        if (type.isInterface()) {
            for (Method method : type.getMethods()) {
                if (method.getName().equals("joinServer") && method.getParameterCount() >= 2) return type;
            }
        }
        for (Class<?> iface : type.getInterfaces()) {
            Class<?> found = findSessionService(iface);
            if (found != null) return found;
        }
        Class<?> parent = type.getSuperclass();
        return parent == null ? null : findSessionService(parent);
    }
}
