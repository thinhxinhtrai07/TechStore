package vn.techstore.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/** Database and file operations stay off Swing's event dispatch thread. */
public final class UiTask {

    private UiTask() {
    }

    public static <T> void run(Window owner,String title,Callable<T> task,Consumer<T> success) {
        var dialog=new JDialog(owner,title,Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        var panel=new JPanel(new BorderLayout(0,16));
        panel.setBorder(new EmptyBorder(22,26,22,26));
        panel.add(Theme.label(title,15,true),BorderLayout.NORTH);
        var bar=new JProgressBar();
        bar.setIndeterminate(true);
        panel.add(bar);
        dialog.setContentPane(panel);
        dialog.setSize(370,132);
        dialog.setLocationRelativeTo(owner);
        new SwingWorker<T,Void>() {
            @Override protected T doInBackground()throws Exception {
                return task.call();
            }
            @Override protected void done() {
                dialog.dispose();
                try {
                    success.accept(get());
                } catch(InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch(ExecutionException ex) {
                    Theme.error(owner,ex.getCause());
                } catch(RuntimeException ex) {
                    Theme.error(owner,ex);
                }
            }
        }
        .execute();
        dialog.setVisible(true);
    }
}
