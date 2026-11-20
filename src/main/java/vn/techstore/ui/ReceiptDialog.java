package vn.techstore.ui;

import vn.techstore.model.Models.*;
import vn.techstore.service.Exports;
import vn.techstore.util.Formats;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.print.PrinterJob;
import java.util.*;
import java.util.List;

final class ReceiptDialog extends JDialog {
    ReceiptDialog(AppFrame app,Snapshot snapshot,Invoice invoice) {
        super(app,"Hóa đơn "+Formats.invoice(invoice.id()),true);
        setSize(740,760);
        setLocationRelativeTo(app);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        var root=new JPanel(new BorderLayout(0,12));
        root.setBorder(new EmptyBorder(16,16,16,16));
        var paper=new JEditorPane("text/html",Exports.receipt(snapshot,invoice));
        paper.setEditable(false);
        paper.setCaretPosition(0);
        root.add(new JScrollPane(paper));
        var buttons=Theme.toolbar(Theme.button("In hóa đơn",true,()-> {
            var job=PrinterJob.getPrinterJob();
            job.setJobName(Formats.invoice(invoice.id()));
            job.setPrintable(paper.getPrintable(null,null));
            if(job.printDialog())UiTask.run(this,"Đang gửi lệnh in",()-> {
                job.print();
                return true;
            },ok-> {
            });
        }),Theme.button("Xuất chi tiết CSV",false,()-> {
            var rows=new ArrayList<List<Object>>();
            for(var l:snapshot.invoiceLines(invoice.id()))rows.add(List.of(Formats.invoice(invoice.id()),l.sku(),snapshot.product(l.sku()).name(),l.quantity(),l.unitPrice(),l.total()));
            app.export(Formats.invoice(invoice.id())+".csv",List.of("Hóa đơn","Mã SP","Tên sản phẩm","Số lượng","Đơn giá VND","Thành tiền VND"),rows);
        }),Theme.button("Đóng",false,this::dispose));
        buttons.setBorder(null);
        root.add(buttons,BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().registerKeyboardAction(e->dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
    }
}
